package com.dtached.uniform.api.dto.response;

public record UniformTemplateResponse(
        Long id,
        String code,
        String displayName,
        String previewUrl,
        Integer displayOrder,
        Boolean active
) {}
