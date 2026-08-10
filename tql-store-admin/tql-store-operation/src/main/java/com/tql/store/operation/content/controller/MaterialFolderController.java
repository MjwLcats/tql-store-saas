package com.tql.store.operation.content.controller;

import com.tql.store.common.api.ApiResponse;
import com.tql.store.operation.content.model.MaterialFolderItemView;
import com.tql.store.operation.content.model.MaterialFolderSaveRequest;
import com.tql.store.operation.content.service.ContentPermissionService;
import com.tql.store.operation.content.service.MaterialFolderService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/operation/material-folders")
public class MaterialFolderController {
    private final MaterialFolderService service;
    private final ContentPermissionService permissions;

    public MaterialFolderController(MaterialFolderService service, ContentPermissionService permissions) {
        this.service = service;
        this.permissions = permissions;
    }

    @GetMapping
    public ApiResponse<List<MaterialFolderItemView>> list(
            @RequestHeader("X-Tenant-Id") Long tenantId,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-Client-Type") String clientType,
            @RequestParam String materialType,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean enabled,
            @RequestParam(required = false) Long parentId) {
        permissions.require(userId, tenantId, clientType, "merchant:content:bgm:view");
        return ApiResponse.success(service.list(tenantId, materialType, keyword, enabled, parentId));
    }

    @PostMapping
    public ApiResponse<Long> create(@RequestHeader("X-Tenant-Id") Long tenantId,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-Client-Type") String clientType,
            @Valid @RequestBody MaterialFolderSaveRequest request) {
        permissions.require(userId, tenantId, clientType, "merchant:content:bgm:create");
        return ApiResponse.success(service.create(tenantId, userId, request));
    }

    @PutMapping("/{id}")
    public ApiResponse<Void> update(@PathVariable Long id,
            @RequestHeader("X-Tenant-Id") Long tenantId,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-Client-Type") String clientType,
            @Valid @RequestBody MaterialFolderSaveRequest request) {
        permissions.require(userId, tenantId, clientType, "merchant:content:bgm:update");
        service.update(tenantId, userId, id, request);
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
