package com.tql.store.operation.content.model;

import java.time.LocalDateTime;

public record EmployeePlatformAuthorizationView(
        String platform,
        boolean authorized,
        String openId,
        LocalDateTime authorizedTime
) {
}
