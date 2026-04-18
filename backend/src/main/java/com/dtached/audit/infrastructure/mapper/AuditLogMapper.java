package com.dtached.audit.infrastructure.mapper;

import com.dtached.audit.api.response.AuditLogDTO;
import com.dtached.audit.domain.entity.AuditLog;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(componentModel = "spring")
public interface AuditLogMapper {

    AuditLogDTO toDTO(AuditLog log);

    List<AuditLogDTO> toDTOList(List<AuditLog> logs);
}
