package com.dtached.uniform.api.dto.response;

import com.dtached.uniform.domain.enums.DesignPath;
import com.dtached.uniform.domain.enums.UniformFileKind;
import com.dtached.uniform.domain.enums.UniformRequestStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record UniformRequestResponse(
        Long id,
        Long teamId,
        String teamName,
        UniformRequestStatus status,
        String shippingStreet,
        String shippingApt,
        String shippingCity,
        String shippingProvince,
        String shippingPostal,
        LocalDate neededByDate,
        LocalDate firstEventDate,
        DesignPath designPath,
        Long uniformTemplateId,
        String primaryColor,
        String secondaryColor,
        String logoOverrideUrl,
        String fontChoice,
        Boolean namesOnBack,
        String designNotes,
        Integer quoteAmountCents,
        String quoteCurrency,
        String quoteNotes,
        LocalDateTime submittedAt,
        LocalDateTime createdAt,
        List<RosterItemResponse> roster,
        List<FileResponse> files
) {
    public record RosterItemResponse(
            Long id, Long playerId, String playerName,
            Integer jerseyNumber, String jerseySize, String shortsSize) {}

    public record FileResponse(
            Long id,
            UniformFileKind kind,
            String originalFilename,
            Long sizeBytes,
            String downloadUrl) {}
}
