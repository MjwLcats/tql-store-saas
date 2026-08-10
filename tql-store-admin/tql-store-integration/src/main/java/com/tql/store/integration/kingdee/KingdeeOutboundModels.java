package com.tql.store.integration.kingdee;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class KingdeeOutboundModels {
    private KingdeeOutboundModels() {}

    public record CreateTaskRequest(
            @NotEmpty List<Long> storeIds,
            @NotNull LocalDate startDate,
            @NotNull LocalDate endDate) {}
    public record StoreOption(Long id, String storeCode, String storeName, String orgNumber) {}
    public record TaskView(Long id, LocalDate rangeStart, LocalDate rangeEnd, String status,
                           int totalItems, int successItems, int failedItems, String creatorName,
                           LocalDateTime startedAt, LocalDateTime finishedAt, LocalDateTime createTime) {}
    public record ItemView(Long id, Long taskId, Long storeId, String storeName, String orgNumber,
                           LocalDate businessDate, String status, int currentPage, int remoteTotal,
                           int receivedCount, int savedCount, int retryCount, String errorMessage,
                           LocalDateTime finishedAt) {}
    public record BillView(Long id, Long storeId, String storeName, String billNo, String billStatusName,
                           String orgNumber, LocalDate businessDate, LocalDateTime auditTime,
                           String departmentName, String requesterName, int entryCount,
                           java.math.BigDecimal totalAmount, LocalDateTime syncTime) {}
}
