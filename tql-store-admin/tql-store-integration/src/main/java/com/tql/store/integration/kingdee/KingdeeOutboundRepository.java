package com.tql.store.integration.kingdee;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Repository
public class KingdeeOutboundRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public KingdeeOutboundRepository(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public int stage(Long tenantId, Long itemId, JsonNode bills) {
        int count = 0;
        if (bills == null || !bills.isArray()) return 0;
        for (JsonNode bill : bills) {
            long billId = requiredLong(bill, "id");
            JsonNode entries = bill.path("billentry");
            if (!entries.isArray()) continue;
            for (JsonNode entry : entries) {
                long entryId = requiredLong(entry, "id");
                var combined = objectMapper.createObjectNode();
                combined.set("bill", bill);
                combined.set("entry", entry);
                jdbc.update("""
                        INSERT INTO kingdee_outbound_staging
                            (tenant_id,item_id,source_bill_id,source_entry_id,raw_json)
                        VALUES (?,?,?,?,?)
                        ON DUPLICATE KEY UPDATE raw_json=VALUES(raw_json)
                        """, tenantId, itemId, billId, entryId, combined.toString());
                count++;
            }
        }
        return count;
    }

    @Transactional
    public int replaceFromStaging(Long tenantId, ItemSource source) {
        var rows = jdbc.query("""
                SELECT raw_json FROM kingdee_outbound_staging
                WHERE tenant_id=? AND item_id=? ORDER BY source_bill_id,source_entry_id
                """, (rs, rowNum) -> read(rs.getString("raw_json")), tenantId, source.itemId());
        jdbc.update("""
                DELETE FROM kingdee_outbound_bill
                WHERE tenant_id=? AND store_id=? AND business_date=?
                """, tenantId, source.storeId(), source.businessDate());
        long currentSourceBill = Long.MIN_VALUE;
        long localBillId = 0;
        int saved = 0;
        for (JsonNode row : rows) {
            JsonNode bill = row.path("bill");
            JsonNode entry = row.path("entry");
            long sourceBillId = requiredLong(bill, "id");
            if (sourceBillId != currentSourceBill) {
                jdbc.update("""
                        INSERT INTO kingdee_outbound_bill
                          (tenant_id,store_id,source_bill_id,bill_no,bill_status,bill_status_name,
                           org_number,org_name,business_date,audit_time,department_number,
                           department_name,requester_number,requester_name,remark,raw_json,
                           sync_item_id,sync_time)
                        VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,NOW())
                        """, tenantId, source.storeId(), sourceBillId, text(bill,"billno"),
                        text(bill,"billstatus"), text(bill,"billstatus_title"),
                        source.orgNumber(), text(bill,"org_name"), source.businessDate(),
                        text(bill,"auditdate"), text(bill,"dept_number"), text(bill,"dept_name"),
                        text(bill,"requser_number"), text(bill,"requser_name"), text(bill,"comment"),
                        bill.toString(), source.itemId());
                localBillId = jdbc.queryForObject(
                        "SELECT id FROM kingdee_outbound_bill WHERE tenant_id=? AND source_bill_id=?",
                        Long.class, tenantId, sourceBillId);
                currentSourceBill = sourceBillId;
            }
            jdbc.update("""
                    INSERT INTO kingdee_outbound_entry
                      (tenant_id,bill_id,source_entry_id,sequence_no,material_id,material_code,
                       material_name,warehouse_code,warehouse_name,quantity,base_quantity,
                       unit_price,amount,lot_number,raw_json)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                    """, tenantId, localBillId, requiredLong(entry,"id"), integer(entry,"seq"),
                    nullableLong(entry,"material_id"), firstText(entry,"materialidNumber","material_number","materialNumber"),
                    firstText(entry,"materialname","material_name","materialName"),
                    text(entry,"warehouse_number"), text(entry,"warehouse_name"),
                    decimal(entry,"qty"), decimal(entry,"baseqty"), decimalOrNull(entry,"price"),
                    decimalOrNull(entry,"amount"), text(entry,"lotnumber"), entry.toString());
            saved++;
        }
        return saved;
    }

    public void clearStaging(Long tenantId, Long itemId) {
        jdbc.update("DELETE FROM kingdee_outbound_staging WHERE tenant_id=? AND item_id=?", tenantId, itemId);
    }

    private JsonNode read(String value) {
        try { return objectMapper.readTree(value); }
        catch (Exception ex) { throw new IllegalStateException("暂存数据无法解析", ex); }
    }
    private long requiredLong(JsonNode node, String name) {
        if (!node.hasNonNull(name)) throw new IllegalArgumentException("金蝶数据缺少字段 " + name);
        return node.path(name).asLong();
    }
    private Long nullableLong(JsonNode node, String name) {
        return node.hasNonNull(name) ? node.path(name).asLong() : null;
    }
    private Integer integer(JsonNode node, String name) {
        return node.hasNonNull(name) ? node.path(name).asInt() : null;
    }
    private String text(JsonNode node, String name) {
        return node.hasNonNull(name) ? node.path(name).asText() : null;
    }
    private String firstText(JsonNode node, String... names) {
        for (String name : names) if (node.hasNonNull(name)) return node.path(name).asText();
        return null;
    }
    private BigDecimal decimal(JsonNode node, String name) {
        return node.hasNonNull(name) ? node.path(name).decimalValue() : BigDecimal.ZERO;
    }
    private BigDecimal decimalOrNull(JsonNode node, String name) {
        return node.hasNonNull(name) ? node.path(name).decimalValue() : null;
    }

    public record ItemSource(Long itemId, Long storeId, String orgNumber, java.time.LocalDate businessDate) {}
}
