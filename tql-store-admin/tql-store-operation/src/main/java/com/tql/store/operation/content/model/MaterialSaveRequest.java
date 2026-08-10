package com.tql.store.operation.content.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record MaterialSaveRequest(
        @NotBlank @Size(max = 128) String materialName,
        @NotBlank @Pattern(regexp = "VIDEO|IMAGE") String materialType,
        @NotNull Long folderId,
        @NotBlank @Size(max = 500) String fileUrl,
        @NotBlank @Size(max = 255) String originalFileName,
        @NotNull Long fileSize,
        @NotBlank @Size(max = 64) String category,
        @Size(max = 500) String tags,
        @Size(max = 1000) String description,
        @NotBlank @Size(max = 32) String copyrightStatus,
        @Size(max = 255) String copyrightNote,
        @NotNull Boolean enabled) {}
