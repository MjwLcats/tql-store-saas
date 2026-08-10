package com.tql.store.operation.content.model;

import java.time.LocalDateTime;

public record MaterialItemView(
        Long id,
        String materialName,
        String materialType,
        Long folderId,
        String fileUrl,
        String originalFileName,
        Long fileSize,
        String category,
        String tags,
        String description,
        String copyrightStatus,
        String copyrightNote,
        boolean enabled,
        LocalDateTime updateTime) {}
