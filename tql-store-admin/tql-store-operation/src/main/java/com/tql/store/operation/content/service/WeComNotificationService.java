package com.tql.store.operation.content.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Service
@ConditionalOnProperty(prefix = "wecom.notification", name = "enabled", havingValue = "true")
public class WeComNotificationService {

    private final RestClient restClient = RestClient.create("https://qyapi.weixin.qq.com");
    private final String corpId;
    private final String corpSecret;
    private final long agentId;
    private final String appBaseUrl;

    public WeComNotificationService(
            @Value("${wecom.notification.corp-id}") String corpId,
            @Value("${wecom.notification.corp-secret}") String corpSecret,
            @Value("${wecom.notification.agent-id}") long agentId,
            @Value("${wecom.notification.app-base-url:}") String appBaseUrl) {
        this.corpId = corpId;
        this.corpSecret = corpSecret;
        this.agentId = agentId;
        this.appBaseUrl = appBaseUrl;
    }

    public void sendTaskStart(String wecomUserId, long taskId, String planName, String deadline) {
        if (corpId.isBlank() || corpSecret.isBlank() || agentId <= 0) {
            throw new IllegalStateException("企业微信自建应用参数未配置完整");
        }
        Map<?, ?> tokenResult = restClient.get()
                .uri(uri -> uri.path("/cgi-bin/gettoken")
                        .queryParam("corpid", corpId)
                        .queryParam("corpsecret", corpSecret).build())
                .retrieve().body(Map.class);
        String token = tokenResult == null ? null : String.valueOf(tokenResult.get("access_token"));
        if (token == null || token.isBlank() || "null".equals(token)) {
            throw new IllegalStateException("获取企业微信 access_token 失败：" + tokenResult);
        }
        String urlLine = appBaseUrl.isBlank() ? "" : "\n任务地址：" + appBaseUrl.replaceAll("/+$", "") + "/content-tasks/" + taskId;
        Map<?, ?> result = restClient.post()
                .uri("/cgi-bin/message/send?access_token={token}", token)
                .body(Map.of(
                        "touser", wecomUserId,
                        "msgtype", "text",
                        "agentid", agentId,
                        "text", Map.of("content",
                                "【内容任务开始提醒】\n任务：" + planName + "\n截止时间：" + deadline + urlLine),
                        "safe", 0,
                        "enable_id_trans", 0))
                .retrieve().body(Map.class);
        int errorCode = result == null || result.get("errcode") == null
                ? -1 : Integer.parseInt(String.valueOf(result.get("errcode")));
        if (errorCode != 0) {
            throw new IllegalStateException("企业微信通知发送失败：" + result);
        }
    }
}
