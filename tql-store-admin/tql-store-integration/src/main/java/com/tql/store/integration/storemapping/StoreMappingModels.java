package com.tql.store.integration.storemapping;

import java.time.LocalDateTime;

public final class StoreMappingModels {
    private StoreMappingModels() {}

    public record SaveRequest(Long kingdeeOrgId, Long hrOrgId) {}
    public record KingdeeOption(Long id, String orgNumber, String orgName, boolean bound) {}
    public record HrOrgOption(Long id, String orgCode, String orgName, boolean bound) {}
    public record MappingView(
            Long systemStoreId, String systemStoreCode, String systemStoreName,
            Long mappingId, Long kingdeeOrgId, String kingdeeOrgNumber, String kingdeeOrgName,
            Long hrOrgId, String hrOrgCode, String hrOrgName,
            String operatorName, java.time.LocalDateTime updateTime) {}
}