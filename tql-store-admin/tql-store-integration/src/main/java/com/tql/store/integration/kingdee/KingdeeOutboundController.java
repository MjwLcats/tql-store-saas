package com.tql.store.integration.kingdee;

import com.tql.store.common.api.ApiResponse;
import com.tql.store.common.api.PageResult;
import com.tql.store.integration.kingdee.KingdeeOutboundModels.*;
import com.tql.store.integration.service.IntegrationPermissionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/integration/kingdee-outbound")
public class KingdeeOutboundController {
    private final KingdeeOutboundService service;
    private final IntegrationPermissionService permission;
    public KingdeeOutboundController(KingdeeOutboundService service,IntegrationPermissionService permission){
        this.service=service;this.permission=permission;
    }
    @GetMapping("/stores")
    public ApiResponse<List<StoreOption>> stores(@RequestHeader("X-User-Id")Long userId,@RequestHeader("X-Tenant-Id")Long tenantId,@RequestHeader("X-Client-Type")String clientType){
        permission.requireSyncPermission(userId,tenantId,clientType);return ApiResponse.success(service.stores(tenantId));
    }
    @PostMapping("/organizations/sync")
    public ApiResponse<Integer> syncOrganizations(@RequestHeader("X-User-Id")Long userId,@RequestHeader("X-Tenant-Id")Long tenantId,@RequestHeader("X-Client-Type")String clientType){
        permission.requireSyncPermission(userId,tenantId,clientType);return ApiResponse.success(service.syncOrganizations(tenantId,userId));
    }
    @GetMapping("/organizations")
    public ApiResponse<List<Map<String,Object>>> organizations(@RequestHeader("X-User-Id")Long userId,@RequestHeader("X-Tenant-Id")Long tenantId,@RequestHeader("X-Client-Type")String clientType){
        permission.requireSyncPermission(userId,tenantId,clientType);return ApiResponse.success(service.organizations(tenantId));
    }
    @PostMapping("/tasks")
    public ApiResponse<Long> create(@RequestHeader("X-User-Id")Long userId,@RequestHeader("X-Tenant-Id")Long tenantId,@RequestHeader("X-Client-Type")String clientType,@Valid @RequestBody CreateTaskRequest request){
        permission.requireSyncPermission(userId,tenantId,clientType);return ApiResponse.success(service.create(tenantId,userId,request));
    }
    @GetMapping("/tasks")
    public ApiResponse<PageResult<TaskView>> tasks(@RequestHeader("X-User-Id")Long userId,@RequestHeader("X-Tenant-Id")Long tenantId,@RequestHeader("X-Client-Type")String clientType,@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="10")int pageSize){
        permission.requireSyncPermission(userId,tenantId,clientType);return ApiResponse.success(service.tasks(tenantId,page,pageSize));
    }
    @GetMapping("/tasks/{id}/items")
    public ApiResponse<List<ItemView>> items(@RequestHeader("X-User-Id")Long userId,@RequestHeader("X-Tenant-Id")Long tenantId,@RequestHeader("X-Client-Type")String clientType,@PathVariable Long id){
        permission.requireSyncPermission(userId,tenantId,clientType);return ApiResponse.success(service.items(tenantId,id));
    }
    @GetMapping("/bills")
    public ApiResponse<PageResult<BillView>> bills(@RequestHeader("X-User-Id")Long userId,@RequestHeader("X-Tenant-Id")Long tenantId,@RequestHeader("X-Client-Type")String clientType,@RequestParam(required=false)Long storeId,@RequestParam(required=false)LocalDate startDate,@RequestParam(required=false)LocalDate endDate,@RequestParam(required=false)String keyword,@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="10")int pageSize){
        permission.requireSyncPermission(userId,tenantId,clientType);return ApiResponse.success(service.bills(tenantId,storeId,startDate,endDate,keyword,page,pageSize));
    }
}
