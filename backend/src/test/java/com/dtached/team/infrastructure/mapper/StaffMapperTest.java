package com.dtached.team.infrastructure.mapper;

import com.dtached.audit.api.response.ActivityFeedItemDTO;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import com.dtached.team.infrastructure.mapper.StaffMapper;

/**
 * Tests that StaffMapper emits a unified ActivityFeedItemDTO for the
 * recent-user activity list — StaffRecentUserDTO was merged into
 * ActivityFeedItemDTO (#196) since both projected User → {name, email,
 * role, createdAt}. Staff payload carries the fixed type="registration"
 * for contract stability with the admin dashboard feed.
 */
class StaffMapperTest {

    private final StaffMapper staffMapper = Mappers.getMapper(StaffMapper.class);

    @Test
    void toActivityFeedItemDTO_mapsNameAndRole() {
        User user = User.builder()
                .id(1L)
                .firstName("Jane")
                .lastName("Doe")
                .email("jane@example.com")
                .role(UserRole.COACH)
                .createdAt(LocalDateTime.of(2026, 4, 1, 12, 0))
                .build();

        ActivityFeedItemDTO dto = staffMapper.toRecentUserActivityDTO(user);

        assertEquals("Jane Doe", dto.getName());
        assertEquals("jane@example.com", dto.getEmail());
        assertEquals("COACH", dto.getRole());
        assertEquals(LocalDateTime.of(2026, 4, 1, 12, 0), dto.getCreatedAt());
        assertEquals("registration", dto.getType());
    }

    @Test
    void toActivityFeedItemDTO_nullRoleMapsToNull() {
        User user = User.builder()
                .firstName("No")
                .lastName("Role")
                .email("nr@example.com")
                .build();

        ActivityFeedItemDTO dto = staffMapper.toRecentUserActivityDTO(user);

        assertEquals("No Role", dto.getName());
        assertNull(dto.getRole());
    }
}
