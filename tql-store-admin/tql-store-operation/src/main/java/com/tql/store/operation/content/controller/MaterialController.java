package com.tql.store.operation.content.controller;

import com.tql.store.common.api.ApiResponse;
import com.tql.store.operation.content.model.MaterialItemView;
import com.tql.store.operation.content.model.MaterialMoveRequest;
import com.tql.store.operation.content.model.MaterialSaveRequest;
import com.tql.store.operation.content.service.ContentPermissionService;
import com.tql.store.operation.content.service.MaterialService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/operation/content-materials")
public class MaterialController {
    private final MaterialService service;
    private final ContentPermissionService permissions;

    public MaterialController(MaterialService service, ContentPermissionService permissions) {
        this.service = service;
        this.permissions = permissions;
    }

    @GetMapping
    public ApiResponse<List<MaterialItemView>> list(
            @RequestHeader("X-Tenant-Id") Long tenantId,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-Client-Type") String clientType,
            @RequestParam String materialType,
            @RequestParam(required = false) Long folderId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Boolean enabled) {
        permissions.require(userId, tenantId, clientType, "merchant:content:bgm:view");
        return ApiResponse.success(service.list(tenantId, materialType, folderId, keyword, category, enabled));
    }

    @PostMapping
    public ApiResponse<Long> create(@RequestHeader("X-Tenant-Id") Long tenantId,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-Client-Type") String clientType,
            @Valid @RequestBody MaterialSaveRequest request) {
        permissions.require(userId, tenantId, clientType, "merchant:content:bgm:create");
        return ApiResponse.success(service.create(tenantId, userId, request));
    }

    @PutMapping("/{id}")
    public ApiResponse<Void> update(@PathVariable Long id,
            @RequestHeader("X-Tenant-Id") Long tenantId,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-Client-Type") String clientType,
            @Valid @RequestBody MaterialSaveRequest request) {
        permissions.require(userId, tenantId, clientType, "merchant:content:bgm:update");
        service.update(tenantId, userId, id, request);
        return ApiResponse.success(null);
    }

    @PostMapping("/{id}/move")
    public ApiResponse<Void> move(@PathVariable Long id,
            @RequestHeader("X-Tenant-Id") Long tenantId,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-Client-Type") String clientType,
            @Valid @RequestBody MaterialMoveRequest request) {
        permissions.require(userId, tenantId, clientType, "merchant:content:bgm:update");
        service.move(tenantId, userId, id, request.folderId());
        return ApiResponse.success(null);
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id,
            @RequestHeader("X-Tenant-Id") Long tenantId,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-Client-Type") String clientType) {
        permissions.require(userId, tenantId, clientType, "merchant:content:bgm:delete");
        service.delete(tenantId, userId, id);
        return ApiResponse.success(null);
    }
}
