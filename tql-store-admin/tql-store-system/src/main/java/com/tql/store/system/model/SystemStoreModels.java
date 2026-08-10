package com.tql.store.system.model;

import java.time.LocalDateTime;

public final class SystemStoreModels {
    private SystemStoreModels() {}

    public record StoreView(
            Long id, Long parentId, String storeCode, String storeName,
            String sourceType, Long hllShopId, String hllShopName,
            Long managerUserId, String managerName, String managerPhone,
            String cityName, String address, String contactPhone,
            Integer status, Integer sortOrder, LocalDateTime createTime, LocalDateTime updateTime) {}

    public record StoreSaveRequest(
            Long parentId,
            String storeCode,
            String storeName,
            String sourceType,
            Long hllShopId,
            Long managerUserId,
            String cityName,
            String address,
            String contactPhone,
            Integer status,
            Integer sortOrder) {}

    public record HllShopOption(
            Long id, String externalShopId, String shopCode, String shopName,
            String cityName, String address, String phone, boolean imported) {}

    public record ManagerOption(Long id, String name, String phone, String employeeNumber) {}
}
