package com.tql.store.operation.content.model;

import java.time.LocalDateTime;

public record BgmItemView(Long id, String bgmName, String fileUrl, String originalFileName,
        Long folderId, String videoType, String mood, String energyLevel, String vocalType, Integer bpm,
        Integer durationSeconds, String copyrightStatus, String copyrightNote,
        boolean enabled, LocalDateTime updateTime) {}
