package com.tql.store.operation.content.controller;

import com.tql.store.common.api.ApiResponse;
import com.tql.store.operation.content.model.EmployeePlatformAuthorizationView;
import com.tql.store.operation.content.model.OAuthStartView;
import com.tql.store.operation.content.model.DouyinSdkDiagnosticView;
import com.tql.store.operation.content.service.DouyinOAuthService;
import com.tql.store.operation.content.service.DouyinOpenApiSdkService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

@RestController
public class EmployeePlatformAuthorizationController {
    private final DouyinOAuthService service;
    private final DouyinOpenApiSdkService sdkService;

    public EmployeePlatformAuthorizationController(DouyinOAuthService service, DouyinOpenApiSdkService sdkService) {
        this.service = service;
        this.sdkService = sdkService;
    }

    @GetMapping("/api/operation/employee/platform-authorizations/douyin/sdk-diagnostic")
    public ApiResponse<DouyinSdkDiagnosticView> sdkDiagnostic() {
        return ApiResponse.success(sdkService.diagnose());
    }

    @GetMapping("/api/operation/employee/platform-authorizations/douyin")
    public ApiResponse<EmployeePlatformAuthorizationView> status(
            @RequestHeader("X-Tenant-Id") Long tenantId,
            @RequestHeader("X-User-Id") Long employeeId) {
        return ApiResponse.success(service.status(tenantId, employeeId));
    }

    @PostMapping("/api/operation/employee/platform-authorizations/douyin/start")
    public ApiResponse<OAuthStartView> start(
            @RequestHeader("X-Tenant-Id") Long tenantId,
            @RequestHeader("X-User-Id") Long employeeId) {
        return ApiResponse.success(service.start(tenantId, employeeId));
    }

    @GetMapping(value = "/api/operation/public/oauth/douyin/callback", produces = MediaType.TEXT_HTML_VALUE)
    public String callback(@RequestParam String code, @RequestParam String state) {
        try {
            service.callback(code, state);
            return page("授权成功", "抖音账号已绑定，请返回同庆楼 App 查看授权状态。", true);
        } catch (RuntimeException error) {
            return page("授权失败", escape(error.getMessage()), false);
        }
    }

    private String page(String title, String message, boolean success) {
        String color = success ? "#00b42a" : "#f53f3f";
        return """
                <!doctype html><html lang="zh-CN"><head><meta charset="utf-8">
                <meta name="viewport" content="width=device-width,initial-scale=1">
                <title>%s</title></head><body style="font-family:system-ui;background:#f5f6f7;padding:48px 24px">
                <main style="max-width:520px;margin:auto;background:#fff;border-radius:16px;padding:32px;text-align:center">
                <h1 style="font-size:24px;color:%s">%s</h1><p style="color:#4e5969;line-height:1.7">%s</p>
                </main></body></html>
                """.formatted(title, color, title, message);
    }

    private String escape(String value) {
        if (value == null) return "授权处理失败，请返回 App 重试。";
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
