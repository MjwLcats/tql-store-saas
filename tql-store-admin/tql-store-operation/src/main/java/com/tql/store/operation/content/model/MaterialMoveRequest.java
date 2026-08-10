package com.tql.store.operation.content.model;

import jakarta.validation.constraints.NotNull;

public record MaterialMoveRequest(
        @NotNull Long folderId) {}
