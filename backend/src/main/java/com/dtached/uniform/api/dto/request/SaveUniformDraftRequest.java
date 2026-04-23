package com.dtached.uniform.api.dto.request;

import com.dtached.uniform.domain.enums.DesignPath;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record SaveUniformDraftRequest(
        @Size(max = 200) String shippingStreet,
        @Size(max = 80)  String shippingApt,
        @Size(max = 120) String shippingCity,
        @Size(max = 60)  String shippingProvince,
        @Size(max = 20)  String shippingPostal,
        LocalDate firstEventDate,
        LocalDate neededByDate,
        DesignPath designPath,
        Long uniformTemplateId,
        @Size(max = 32) String primaryColor,
        @Size(max = 32) String secondaryColor,
        @Size(max = 40) String fontChoice,
        Boolean namesOnBack,
        String designNotes,
        List<RosterItemDto> roster
) {}
