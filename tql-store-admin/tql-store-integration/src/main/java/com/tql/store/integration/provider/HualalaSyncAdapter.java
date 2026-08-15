package com.tql.store.integration.provider;

import com.tql.store.integration.hualala.HualalaBillRecord;
import com.tql.store.integration.hualala.HualalaBillRepository;
import com.tql.store.integration.hualala.HualalaOpenApiClient;
import com.tql.store.integration.hualala.HualalaSalesStore;
import com.tql.store.integration.hualala.HualalaShopRecord;
import com.tql.store.integration.hualala.HualalaShopRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@Component
public class HualalaSyncAdapter implements ThirdPartySyncAdapter {

    private final HualalaOpenApiClient openApiClient;
    private final HualalaShopRepository shopRepository;
    private final HualalaBillRepository billRepository;

    public HualalaSyncAdapter(
            HualalaOpenApiClient openApiClient,
            HualalaShopRepository shopRepository,
            HualalaBillRepository billRepository) {
        this.openApiClient = openApiClient;
        this.shopRepository = shopRepository;
        this.billRepository = billRepository;
    }

    @Override
    public String provider() {
        return "HUALALA";
    }

    @Override
    public SyncExecutionResult sync(SyncExecutionContext context) {
        if ("SHOP".equals(context.dataType())) {
            List<HualalaShopRecord> shops = openApiClient.queryGroupShops();
            int saved = shopRepository.upsertAll(context.tenantId(), context.taskId(), shops);
            return new SyncExecutionResult(shops.size(), saved, shops.size() - saved);
        }
        if ("BILL".equals(context.dataType())) {
            return syncBills(context);
        }
        throw new IllegalStateException("当前尚未实现该哗啦啦数据类型同步");
    }

    private SyncExecutionResult syncBills(SyncExecutionContext context) {
        List<HualalaSalesStore> stores = billRepository.findEnabledStores(context.tenantId(), context.storeIds());
        if (stores.isEmpty()) {
            throw new IllegalStateException("当前租户没有已启用且已绑定哗啦啦的系统门店");
        }
        int total = 0;
        int saved = 0;
        for (LocalDate date = context.rangeStart(); !date.isAfter(context.rangeEnd()); date = date.plusDays(1)) {
            for (HualalaSalesStore store : stores) {
                List<HualalaBillRecord> bills = openApiClient.queryShopBills(store.externalShopId(), date);
                total += bills.size();
                saved += billRepository.replaceDay(context.tenantId(), context.taskId(), store, date, bills);
            }
        }
        return new SyncExecutionResult(total, saved, total - saved);
    }
}
