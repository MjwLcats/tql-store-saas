package com.tql.store.integration.storemapping;

import com.tql.store.common.api.ApiResponse;
import com.tql.store.common.api.PageResult;
import com.tql.store.integration.service.IntegrationPermissionService;
import com.tql.store.integration.storemapping.StoreMappingModels.*;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/integration/store-mappings")
public class StoreMappingController {
    private final StoreMappingService service;
    private final IntegrationPermissionService permission;
    public StoreMappingController(StoreMappingService service, IntegrationPermissionService permission){
        this.service=service;this.permission=permission;
    }
    @GetMapping
    public ApiResponse<PageResult<MappingView>> list(
            @RequestHeader("X-User-Id")Long userId,@RequestHeader("X-Tenant-Id")Long tenantId,
            @RequestHeader("X-Client-Type")String clientType,@RequestParam(required=false)String keyword,
            @RequestParam(required=false)Boolean bound,@RequestParam(defaultValue="1")int page,
            @RequestParam(defaultValue="10")int pageSize){
        permission.requireSyncPermission(userId,tenantId,clientType);
        return ApiResponse.success(service.list(tenantId,keyword,bound,page,pageSize));
    }
    @GetMapping("/kingdee-options")
    public ApiResponse<List<KingdeeOption>> options(
            @RequestHeader("X-User-Id")Long userId,@RequestHeader("X-Tenant-Id")Long tenantId,
            @RequestHeader("X-Client-Type")String clientType,@RequestParam(required=false)String keyword){
        permission.requireSyncPermission(userId,tenantId,clientType);
        return ApiResponse.success(service.kingdeeOptions(tenantId,keyword));
    }
    @GetMapping("/hr-org-options")
    public ApiResponse<List<HrOrgOption>> hrOptions(
            @RequestHeader("X-User-Id")Long userId,@RequestHeader("X-Tenant-Id")Long tenantId,
            @RequestHeader("X-Client-Type")String clientType,@RequestParam(required=false)String keyword){
        permission.requireSyncPermission(userId,tenantId,clientType);
        return ApiResponse.success(service.hrOrgOptions(tenantId,keyword));
    }
    @PutMapping("/{systemStoreId}")
    public ApiResponse<Void> bind(
            @RequestHeader("X-User-Id")Long userId,@RequestHeader("X-Tenant-Id")Long tenantId,
            @RequestHeader("X-Client-Type")String clientType,@PathVariable Long systemStoreId,
            @Valid @RequestBody SaveRequest request){
        permission.requireSyncPermission(userId,tenantId,clientType);
        service.bind(tenantId,userId,systemStoreId,request.kingdeeOrgId(),request.hrOrgId());return ApiResponse.success(null);
    }
    @DeleteMapping("/{systemStoreId}")
    public ApiResponse<Void> unbindKingdee(
            @RequestHeader("X-User-Id")Long userId,@RequestHeader("X-Tenant-Id")Long tenantId,
            @RequestHeader("X-Client-Type")String clientType,@PathVariable Long systemStoreId){
        permission.requireSyncPermission(userId,tenantId,clientType);
        service.unbindKingdee(tenantId,systemStoreId);return ApiResponse.success(null);
    }
    @DeleteMapping("/{systemStoreId}/hr-org")
    public ApiResponse<Void> unbindHrOrg(
            @RequestHeader("X-User-Id")Long userId,@RequestHeader("X-Tenant-Id")Long tenantId,
            @RequestHeader("X-Client-Type")String clientType,@PathVariable Long systemStoreId){
        permission.requireSyncPermission(userId,tenantId,clientType);
        service.unbindHrOrg(tenantId,systemStoreId);return ApiResponse.success(null);
    }
}