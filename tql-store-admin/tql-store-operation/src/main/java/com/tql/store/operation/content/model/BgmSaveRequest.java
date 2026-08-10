package com.tql.store.operation.content.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BgmSaveRequest(
        @NotBlank @Size(max = 128) String bgmName,
        @NotBlank @Size(max = 500) String fileUrl,
        @NotBlank @Size(max = 128) String originalFileName,
        @NotNull Long folderId,
        @NotBlank @Size(max = 64) String videoType,
        @NotBlank @Size(max = 64) String mood,
        @NotBlank @Size(max = 32) String energyLevel,
        @NotBlank @Size(max = 32) String vocalType,
        @Min(1) @Max(300) Integer bpm,
        @Min(1) Integer durationSeconds,
        @NotBlank @Size(max = 32) String copyrightStatus,
        @Size(max = 255) String copyrightNote,
        @NotNull Boolean enabled
) {}
