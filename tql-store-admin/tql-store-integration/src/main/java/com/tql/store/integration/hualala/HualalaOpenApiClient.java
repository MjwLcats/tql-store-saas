package com.tql.store.integration.hualala;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Component
public class HualalaOpenApiClient {

    private static final DateTimeFormatter SOURCE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final HualalaProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public HualalaOpenApiClient(HualalaProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.restClient = RestClient.builder().baseUrl(properties.url()).build();
    }

    public List<HualalaShopRecord> queryGroupShops() {
        properties.validate();
        long timestamp = System.currentTimeMillis();
        String requestBody = buildRequestBody();
        String signature = md5(properties.appKey() + properties.appSecret() + timestamp + requestBody);
        String responseBody = restClient.post()
                .uri("/doc/getAllShop")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .header("traceID", UUID.randomUUID().toString())
                .header("groupID", properties.groupId())
                .body(form(timestamp, signature, requestBody))
                .retrieve()
                .body(String.class);
        return parseResponse(responseBody);
    }

    public List<HualalaBillRecord> queryShopBills(String shopId, LocalDate reportDate) {
        properties.validate();
        if (shopId == null || shopId.isBlank()) {
            throw new IllegalArgumentException("哗啦啦门店ID不能为空");
        }
        if (reportDate == null) {
            throw new IllegalArgumentException("营业日期不能为空");
        }
        int pageSize = 50;
        int pageNo = 1;
        int totalSize = Integer.MAX_VALUE;
        List<HualalaBillRecord> bills = new ArrayList<>();
        while (bills.size() < totalSize) {
            JsonNode data = queryBillPage(shopId, reportDate, pageNo, pageSize);
            JsonNode pageInfo = data.path("pageResponseInfo");
            totalSize = integer(pageInfo, "totalSize", 0);
            JsonNode billDetails = data.path("billDetail");
            if (!billDetails.isArray()) {
                throw new IllegalStateException("哗啦啦账单接口缺少 billDetail");
            }
            for (JsonNode bill : billDetails) {
                bills.add(new HualalaBillRecord(
                        bill.deepCopy(), nodes(bill.path("foodDetail")), nodes(bill.path("payDetail"))));
            }
            if (billDetails.isEmpty() || bills.size() >= totalSize) {
                break;
            }
            pageNo++;
        }
        return bills;
    }

    private JsonNode queryBillPage(String shopId, LocalDate reportDate, int pageNo, int pageSize) {
        long timestamp = System.currentTimeMillis();
        String requestBody;
        try {
            requestBody = objectMapper.writeValueAsString(objectMapper.createObjectNode()
                    .put("groupID", Long.parseLong(properties.groupId()))
                    .put("shopID", Long.parseLong(shopId))
                    .put("reportDate", Integer.parseInt(reportDate.format(DateTimeFormatter.BASIC_ISO_DATE)))
                    .put("pageNo", pageNo)
                    .put("pageSize", pageSize));
        } catch (JsonProcessingException | NumberFormatException exception) {
            throw new IllegalStateException("哗啦啦账单请求参数不正确", exception);
        }
        String signature = md5(properties.appKey() + properties.appSecret() + timestamp + requestBody);
        String responseBody = restClient.post()
                .uri("/report/getShopBillDetail")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .header("traceID", UUID.randomUUID().toString())
                .header("groupID", properties.groupId())
                .header("shopID", shopId)
                .body(form(timestamp, signature, requestBody))
                .retrieve()
                .body(String.class);
        return parseBillPage(responseBody);
    }

    private JsonNode parseBillPage(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            throw new IllegalStateException("哗啦啦账单接口返回为空");
        }
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            if ("10012_204".equals(text(root, "code"))) {
                var emptyData = objectMapper.createObjectNode();
                emptyData.putObject("responseHeader").put("code", "000").put("msg", text(root, "message"));
                emptyData.putObject("pageResponseInfo").put("totalSize", "0");
                emptyData.putArray("billDetail");
                return emptyData;
            }
            if (!"000".equals(text(root, "code"))) {
                throw new IllegalStateException("哗啦啦账单接口调用失败：" + text(root, "message"));
            }
            JsonNode data = root.path("data");
            JsonNode responseHeader = data.path("responseHeader");
            if (!"000".equals(text(responseHeader, "code"))) {
                throw new IllegalStateException("哗啦啦账单接口业务失败：" + text(responseHeader, "msg"));
            }
            return data;
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("哗啦啦账单接口返回的 JSON 无法解析", exception);
        }
    }

    private List<JsonNode> nodes(JsonNode array) {
        if (!array.isArray()) return List.of();
        List<JsonNode> result = new ArrayList<>(array.size());
        array.forEach(node -> result.add(node.deepCopy()));
        return List.copyOf(result);
    }

    private int integer(JsonNode node, String field, int defaultValue) {
        String value = text(node, field);
        if (value == null || value.isBlank()) return defaultValue;
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new IllegalStateException("哗啦啦账单分页字段格式不正确：" + field, exception);
        }
    }

    private MultiValueMap<String, String> form(long timestamp, String signature, String requestBody) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("timestamp", String.valueOf(timestamp));
        form.add("appKey", properties.appKey());
        form.add("signature", signature);
        form.add("version", properties.version());
        form.add("requestBody", requestBody);
        return form;
    }

    private String buildRequestBody() {
        try {
            return objectMapper.writeValueAsString(objectMapper.createObjectNode()
                    .put("groupID", Long.parseLong(properties.groupId())));
        } catch (JsonProcessingException | NumberFormatException exception) {
            throw new IllegalStateException("哗啦啦 groupId 配置不正确", exception);
        }
    }

    private List<HualalaShopRecord> parseResponse(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            throw new IllegalStateException("哗啦啦门店接口返回为空");
        }
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            if (!"000".equals(text(root, "code"))) {
                throw new IllegalStateException("哗啦啦门店接口调用失败：" + text(root, "message"));
            }
            JsonNode data = root.path("data");
            JsonNode result = data.path("result");
            if (!result.isMissingNode() && !"000".equals(text(result, "code"))) {
                throw new IllegalStateException("哗啦啦门店接口业务失败：" + text(result, "message"));
            }
            JsonNode shopList = data.path("shopInfoList");
            if (!shopList.isArray()) {
                throw new IllegalStateException("哗啦啦门店接口缺少 shopInfoList");
            }
            List<HualalaShopRecord> shops = new ArrayList<>(shopList.size());
            for (JsonNode shop : shopList) {
                shops.add(toRecord(shop));
            }
            return shops;
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("哗啦啦门店接口返回的 JSON 无法解析", exception);
        }
    }

    private HualalaShopRecord toRecord(JsonNode shop) throws JsonProcessingException {
        return new HualalaShopRecord(
                text(shop, "shopID"),
                text(shop, "groupID"),
                text(shop, "orgCode"),
                text(shop, "shopName"),
                text(shop, "brandID"),
                text(shop, "brandName"),
                text(shop, "businessModel"),
                text(shop, "operationMode"),
                text(shop, "status"),
                text(shop, "shopCity"),
                text(shop, "shopCityName"),
                text(shop, "shopAddress"),
                text(shop, "shopPhone"),
                text(shop, "shopOpenTime"),
                text(shop, "imagePath"),
                decimal(shop, "mapLongitudeValueBaiDu"),
                decimal(shop, "mapLatitudeValueBaiDu"),
                text(shop, "action"),
                sourceTime(shop, "createTime"),
                sourceTime(shop, "actionTime"),
                objectMapper.writeValueAsString(shop));
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private BigDecimal decimal(JsonNode node, String field) {
        String value = text(node, field);
        if (value == null || value.isBlank()) return null;
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private LocalDateTime sourceTime(JsonNode node, String field) {
        String value = text(node, field);
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDateTime.parse(value, SOURCE_TIME_FORMAT);
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }

    private String md5(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("MD5").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("当前 JDK 不支持 MD5", exception);
        }
    }
}
