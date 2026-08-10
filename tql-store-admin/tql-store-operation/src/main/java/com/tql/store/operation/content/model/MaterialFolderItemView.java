package com.tql.store.operation.content.model;

import java.time.LocalDateTime;

public record MaterialFolderItemView(
        Long id,
        String folderName,
        String materialType,
        Long parentId,
        boolean enabled,
        Integer sortOrder,
        Long itemCount,
        LocalDateTime updateTime) {}
