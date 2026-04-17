package com.dtached.mapper;

import com.dtached.dto.AuditLogDTO;
import com.dtached.model.AuditLog;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(componentModel = "spring")
public interface AuditLogMapper {

    AuditLogDTO toDTO(AuditLog log);

    List<AuditLogDTO> toDTOList(List<AuditLog> logs);
}
