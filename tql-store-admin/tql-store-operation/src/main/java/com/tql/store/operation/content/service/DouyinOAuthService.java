package com.tql.store.operation.content.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tql.store.operation.content.model.EmployeePlatformAuthorizationView;
import com.tql.store.operation.content.model.OAuthStartView;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;

@Service
public class DouyinOAuthService {
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final RestClient douyinClient;
    private final SecureRandom secureRandom = new SecureRandom();
    private final String clientKey;
    private final String clientSecret;
    private final String redirectUri;

    public DouyinOAuthService(
            JdbcTemplate jdbcTemplate,
            ObjectMapper objectMapper,
            RestClient.Builder restClientBuilder,
            @Value("${douyin.open-api.client-key:}") String clientKey,
            @Value("${douyin.open-api.client-secret:}") String clientSecret,
            @Value("${douyin.open-api.redirect-uri:}") String redirectUri) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
        this.douyinClient = restClientBuilder.baseUrl("https://open.douyin.com").build();
        this.clientKey = clientKey.trim();
        this.clientSecret = clientSecret.trim();
        this.redirectUri = redirectUri.trim();
    }

    @Transactional
    public OAuthStartView start(Long tenantId, Long employeeId) {
        requireConfigured();
        Integer employeeCount = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM sys_merchant_user
                WHERE id = ? AND tenant_id = ? AND status = 1 AND login_enabled = 1 AND deleted = 0
                """, Integer.class, employeeId, tenantId);
        if (employeeCount == null || employeeCount == 0) throw new IllegalArgumentException("当前员工不可用");

        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        jdbcTemplate.update("""
                INSERT INTO ops_content_oauth_state
                    (tenant_id, employee_id, platform, state_hash, expires_at)
                VALUES (?, ?, 'DOUYIN', ?, ?)
                """, tenantId, employeeId, sha256(state), LocalDateTime.now().plusMinutes(10));

        String authorizationUrl = UriComponentsBuilder
                .fromUriString("https://open.douyin.com/platform/oauth/connect/")
                .queryParam("client_key", clientKey)
                .queryParam("response_type", "code")
                .queryParam("scope", "user_info")
                .queryParam("redirect_uri", redirectUri)
                .queryParam("state", state)
                .build().encode(StandardCharsets.UTF_8).toUriString();
        return new OAuthStartView(authorizationUrl);
    }

    public EmployeePlatformAuthorizationView status(Long tenantId, Long employeeId) {
        List<EmployeePlatformAuthorizationView> records = jdbcTemplate.query("""
                SELECT platform_account_id, update_time
                FROM ops_content_platform_account
                WHERE tenant_id = ? AND employee_id = ? AND platform = '抖音'
                  AND status = 'ACTIVE' AND deleted = 0
                ORDER BY id DESC LIMIT 1
                """, (rs, rowNum) -> new EmployeePlatformAuthorizationView(
                "抖音", true, rs.getString("platform_account_id"),
                rs.getTimestamp("update_time").toLocalDateTime()), tenantId, employeeId);
        return records.isEmpty()
                ? new EmployeePlatformAuthorizationView("抖音", false, null, null)
                : records.get(0);
    }

    @Transactional
    public void callback(String code, String state) {
        requireConfigured();
        if (code == null || code.isBlank() || state == null || state.isBlank()) {
            throw new IllegalArgumentException("授权回调参数不完整");
        }
        List<OAuthOwner> owners = jdbcTemplate.query("""
                SELECT id, tenant_id, employee_id
                FROM ops_content_oauth_state
                WHERE state_hash = ? AND platform = 'DOUYIN' AND consumed_time IS NULL
                  AND expires_at > CURRENT_TIMESTAMP(3)
                FOR UPDATE
                """, (rs, rowNum) -> new OAuthOwner(
                rs.getLong("id"), rs.getLong("tenant_id"), rs.getLong("employee_id")), sha256(state));
        if (owners.isEmpty()) throw new IllegalArgumentException("授权请求已失效，请返回 App 重新发起");
        OAuthOwner owner = owners.get(0);
        int consumed = jdbcTemplate.update("""
                UPDATE ops_content_oauth_state SET consumed_time = CURRENT_TIMESTAMP(3)
                WHERE id = ? AND consumed_time IS NULL
                """, owner.id());
        if (consumed != 1) throw new IllegalArgumentException("授权请求已被使用");

        String openId = exchangeOpenId(code.trim());
        jdbcTemplate.update("""
                INSERT INTO ops_content_platform_account
                    (tenant_id, platform, account_name, platform_account_id, account_type,
                     organization_id, employee_id, status, create_by, update_by)
                SELECT ?, '抖音', '抖音授权账号', ?, '个人', organization_id, id,
                       'ACTIVE', id, id
                FROM sys_merchant_user
                WHERE id = ? AND tenant_id = ? AND deleted = 0
                ON DUPLICATE KEY UPDATE
                    employee_id = VALUES(employee_id), organization_id = VALUES(organization_id),
                    status = 'ACTIVE', update_by = VALUES(update_by), update_time = CURRENT_TIMESTAMP(3)
                """, owner.tenantId(), openId, owner.employeeId(), owner.tenantId());
    }

    private String exchangeOpenId(String code) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_key", clientKey);
        form.add("client_secret", clientSecret);
        form.add("code", code);
        form.add("grant_type", "authorization_code");
        String response = douyinClient.post()
                .uri("/oauth/access_token/")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve().body(String.class);
        try {
            JsonNode data = objectMapper.readTree(response).path("data");
            if (data.path("error_code").asInt(-1) != 0 || data.path("open_id").asText().isBlank()) {
                throw new IllegalArgumentException(data.path("description").asText("抖音授权失败"));
            }
            return data.path("open_id").asText();
        } catch (IllegalArgumentException businessError) {
            throw businessError;
        } catch (Exception parseError) {
            throw new IllegalStateException("无法解析抖音授权结果", parseError);
        }
    }

    private void requireConfigured() {
        if (clientKey.isBlank() || clientSecret.isBlank() || redirectUri.isBlank()) {
            throw new IllegalStateException("抖音授权尚未配置，请联系管理员");
        }
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (Exception error) {
            throw new IllegalStateException("无法生成OAuth状态摘要", error);
        }
    }

    private record OAuthOwner(Long id, Long tenantId, Long employeeId) {}
}
