package com.tql.store.integration.kingdee;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.UUID;

@Component
public class KingdeeOutboundClient {
    private static final String TOKEN_PATH = "/ierp/kapi/oauth2/getToken";
    private static final String QUERY_PATH = "/ierp/kapi/v2/ahkd/im/im_materialreqoutbill/Query";
    private static final String ORG_QUERY_PATH = "/ierp/kapi/v2/ahkd/base/bos_org/Query";
    private final KingdeeOutboundProperties properties;
    private volatile String token;

    public KingdeeOutboundClient(KingdeeOutboundProperties properties) {
        this.properties = properties;
    }

    public Page fetch(LocalDate date, String orgNumber, int pageNo) {
        requireConfigured();
        URI uri = UriComponentsBuilder.fromHttpUrl(properties.getBaseUrl())
                .path(QUERY_PATH)
                .queryParam("AuditStartDate", date + " 00:00:00")
                .queryParam("AuditEndDate", date + " 23:59:59")
                .queryParam("pageNo", pageNo)
                .queryParam("pageSize", Math.max(1, Math.min(properties.getPageSize(), 500)))
                .queryParam("org_number", orgNumber)
                .build().encode().toUri();
        JsonNode root = client().get().uri(uri)
                .header("accessToken", accessToken())
                .retrieve().body(JsonNode.class);
        if (root == null || root.path("status").isBoolean() && !root.path("status").asBoolean()) {
            throw new IllegalStateException(root == null ? "金蝶返回为空" : root.path("message").asText("金蝶查询失败"));
        }
        JsonNode page = root.path("data").path("data");
        if (!page.path("rows").isArray()) page = root.path("data");
        JsonNode rows = page.path("rows");
        int total = page.path("totalCount").asInt(rows.isArray() ? rows.size() : 0);
        int pageSize = page.path("pageSize").asInt(properties.getPageSize());
        return new Page(rows, total, pageSize);
    }

    public Page fetchOrganizations(int pageNo) {
        requireConfigured();
        URI uri = UriComponentsBuilder.fromHttpUrl(properties.getBaseUrl())
                .path(ORG_QUERY_PATH)
                .queryParam("StartDate", "1900-01-01 00:00:00")
                .queryParam("EndDate", "2035-01-01 00:00:00")
                .queryParam("orgpattern_name", "*")
                .queryParam("number", "*")
                .queryParam("pageNo", pageNo)
                .queryParam("pageSize", 2000)
                .build().encode().toUri();
        JsonNode root = client().get().uri(uri)
                .header("accessToken", accessToken())
                .retrieve().body(JsonNode.class);
        if (root == null || root.path("status").isBoolean() && !root.path("status").asBoolean()) {
            throw new IllegalStateException(root == null ? "金蝶业务单元返回为空"
                    : root.path("message").asText("金蝶业务单元查询失败"));
        }
        JsonNode data = root.path("data");
        JsonNode rows = data.path("rows");
        int total = data.path("totalCount").asInt(rows.isArray() ? rows.size() : 0);
        int size = data.path("pageSize").asInt(2000);
        return new Page(rows, total, size);
    }

    private RestClient client() {
        return RestClient.builder().baseUrl(properties.getBaseUrl()).build();
    }

    private synchronized String accessToken() {
        if (token != null && !token.isBlank()) return token;
        JsonNode response = client().post().uri(TOKEN_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "client_id", properties.getClientId(),
                        "client_secret", properties.getClientSecret(),
                        "username", properties.getUsername(),
                        "accountId", properties.getAccountId(),
                        "language", "zh_CN",
                        "nonce", UUID.randomUUID().toString(),
                        "timestamp", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                )).retrieve().body(JsonNode.class);
        JsonNode data = response == null ? null : (response.path("data").isObject() ? response.path("data") : response);
        token = data == null ? null : firstText(data, "access_token", "accessToken");
        if (token == null || token.isBlank()) {
            throw new IllegalStateException(response == null ? "金蝶认证返回为空" : response.path("message").asText("金蝶认证失败"));
        }
        return token;
    }

    private String firstText(JsonNode node, String... names) {
        for (String name : names) if (node.hasNonNull(name)) return node.get(name).asText();
        return null;
    }

    private void requireConfigured() {
        if (!properties.isEnabled()) throw new IllegalStateException("本地金蝶同步未启用，请配置 KINGDEE_SYNC_ENABLED");
        if (properties.getBaseUrl().isBlank() || properties.getClientId().isBlank()
                || properties.getClientSecret().isBlank() || properties.getUsername().isBlank()
                || properties.getAccountId().isBlank()) {
            throw new IllegalStateException("本地金蝶同步配置不完整");
        }
    }

    public record Page(JsonNode rows, int totalCount, int pageSize) {}
}
