package com.tql.store.operation.content.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record MaterialFolderSaveRequest(
        @NotBlank @Size(max = 128) String folderName,
        @NotBlank @Pattern(regexp = "VIDEO|AUDIO|IMAGE") String materialType,
        @NotNull Long parentId,
        @NotNull Boolean enabled,
        @NotNull Integer sortOrder) {}
