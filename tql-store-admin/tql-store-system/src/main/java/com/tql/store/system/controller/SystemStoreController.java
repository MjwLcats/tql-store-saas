package com.tql.store.system.controller;

import com.tql.store.common.api.ApiResponse;
import com.tql.store.common.api.PageResult;
import com.tql.store.system.model.SystemStoreModels.HllShopOption;
import com.tql.store.system.model.SystemStoreModels.ManagerOption;
import com.tql.store.system.model.SystemStoreModels.StoreSaveRequest;
import com.tql.store.system.model.SystemStoreModels.StoreView;
import com.tql.store.system.service.RbacService;
import com.tql.store.system.service.SystemStoreService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/system/store-management")
public class SystemStoreController {
    private final SystemStoreService service;
    private final RbacService rbac;

    public SystemStoreController(SystemStoreService service, RbacService rbac) {
        this.service = service;
        this.rbac = rbac;
    }

    @GetMapping
    public ApiResponse<PageResult<StoreView>> list(
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-Tenant-Id") Long tenantId,
            @RequestHeader("X-Client-Type") String clientType,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String sourceType,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        rbac.requirePermission(userId, tenantId, clientType, "store");
        return ApiResponse.success(service.list(tenantId, keyword, status, sourceType, page, pageSize));
    }

    @GetMapping("/hll-options")
    public ApiResponse<List<HllShopOption>> hllOptions(
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-Tenant-Id") Long tenantId,
            @RequestHeader("X-Client-Type") String clientType,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long currentStoreId) {
        rbac.requirePermission(userId, tenantId, clientType, "store");
        return ApiResponse.success(service.hllOptions(tenantId, keyword, currentStoreId));
    }

    @GetMapping("/manager-options")
    public ApiResponse<List<ManagerOption>> managerOptions(
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-Tenant-Id") Long tenantId,
            @RequestHeader("X-Client-Type") String clientType,
            @RequestParam(required = false) String keyword) {
        rbac.requirePermission(userId, tenantId, clientType, "store");
        return ApiResponse.success(service.managerOptions(tenantId, keyword));
    }

    @PostMapping
    public ApiResponse<Long> create(
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-Tenant-Id") Long tenantId,
            @RequestHeader("X-Client-Type") String clientType,
            @RequestBody StoreSaveRequest request) {
        rbac.requirePermissionCode(userId, tenantId, clientType, "merchant:system:store:create");
        return ApiResponse.success(service.create(tenantId, userId, request));
    }

    @PutMapping("/{id}")
    public ApiResponse<Void> update(
            @PathVariable Long id,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-Tenant-Id") Long tenantId,
            @RequestHeader("X-Client-Type") String clientType,
            @RequestBody StoreSaveRequest request) {
        rbac.requirePermissionCode(userId, tenantId, clientType, "merchant:system:store:update");
        service.update(id, tenantId, userId, request);
        return ApiResponse.success(null);
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(
            @PathVariable Long id,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-Tenant-Id") Long tenantId,
            @RequestHeader("X-Client-Type") String clientType) {
        rbac.requirePermissionCode(userId, tenantId, clientType, "merchant:system:store:delete");
        service.delete(id, tenantId);
        return ApiResponse.success(null);
    }
}
