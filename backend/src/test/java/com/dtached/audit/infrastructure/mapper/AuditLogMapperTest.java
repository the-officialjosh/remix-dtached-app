package com.dtached.audit.infrastructure.mapper;

import com.dtached.audit.api.response.AuditLogDTO;
import com.dtached.audit.domain.entity.AuditLog;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import com.dtached.player.domain.entity.Player;

class AuditLogMapperTest {

    private final AuditLogMapper mapper = Mappers.getMapper(AuditLogMapper.class);

    @Test
    void toDTO_shouldMapAllFields() {
        LocalDateTime now = LocalDateTime.of(2026, 4, 17, 12, 0, 0);
        Map<String, Object> previousData = Map.of("field", "oldValue", "count", 5);

        AuditLog log = AuditLog.builder()
                .id(1L)
                .entityType("PLAYER")
                .entityId(42L)
                .action("UPDATE")
                .performedBy(99L)
                .previousData(previousData)
                .description("Player profile updated")
                .createdAt(now)
                .build();

        AuditLogDTO dto = mapper.toDTO(log);

        assertNotNull(dto);
        assertEquals(1L, dto.getId());
        assertEquals("PLAYER", dto.getEntityType());
        assertEquals(42L, dto.getEntityId());
        assertEquals("UPDATE", dto.getAction());
        assertEquals(99L, dto.getPerformedBy());
        assertEquals(previousData, dto.getPreviousData());
        assertEquals("Player profile updated", dto.getDescription());
        assertEquals(now, dto.getCreatedAt());
    }

    @Test
    void toDTO_shouldReturnNullForNull() {
        AuditLogDTO dto = mapper.toDTO(null);
        assertNull(dto);
    }

    @Test
    void toDTOList_shouldHandleEmptyList() {
        List<AuditLogDTO> result = mapper.toDTOList(List.of());
        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void toDTOList_shouldMapMultipleEntries() {
        AuditLog log1 = AuditLog.builder()
                .id(1L)
                .entityType("TEAM")
                .entityId(10L)
                .action("CREATE")
                .createdAt(LocalDateTime.now())
                .build();
        AuditLog log2 = AuditLog.builder()
                .id(2L)
                .entityType("PLAYER")
                .entityId(20L)
                .action("DELETE")
                .createdAt(LocalDateTime.now())
                .build();

        List<AuditLogDTO> result = mapper.toDTOList(List.of(log1, log2));

        assertEquals(2, result.size());
        assertEquals(1L, result.get(0).getId());
        assertEquals("TEAM", result.get(0).getEntityType());
        assertEquals(2L, result.get(1).getId());
        assertEquals("PLAYER", result.get(1).getEntityType());
    }
}
