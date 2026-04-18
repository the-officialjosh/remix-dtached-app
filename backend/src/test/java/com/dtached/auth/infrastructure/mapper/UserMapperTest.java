package com.dtached.auth.infrastructure.mapper;


import com.dtached.audit.api.response.AuditLogDTO;
import com.dtached.admin.api.response.AdminUserDTO;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.AccountType;
import com.dtached.auth.domain.enums.AuthProvider;
import com.dtached.shared.domain.enums.UserRole;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import com.dtached.auth.infrastructure.mapper.UserMapper;
import com.dtached.team.api.response.CoachTeamDTO;
import com.dtached.team.api.response.TeamInviteDTO;

/**
 * Tests that UserMapper produces AdminUserDTO with the same shape as
 * the legacy static {@code AdminUserDTO::from(User)} it replaces. Moving
 * the mapping to MapStruct aligns with the master-plan convention
 * (CoachTeamDTO / TeamInviteDTO / AuditLogDTO) — no more static factory
 * methods on DTOs.
 */
class UserMapperTest {

    private final UserMapper userMapper = Mappers.getMapper(UserMapper.class);

    @Test
    void toAdminUserDTO_mapsAllSafeFields() {
        User u = User.builder()
                .id(17L)
                .email("jane@example.com")
                .firstName("Jane")
                .lastName("Doe")
                .photoUrl("https://cdn.example.com/j.png")
                .role(UserRole.COACH)
                .accountType(AccountType.PLAYER)
                .isActive(true)
                .emailConfirmed(true)
                .mustResetPassword(false)
                .twoFactorEnabled(false)
                .userTag("JDOE01")
                .authProvider(AuthProvider.GOOGLE)
                .createdAt(LocalDateTime.of(2026, 1, 1, 0, 0))
                .build();

        AdminUserDTO dto = userMapper.toAdminUserDTO(u);

        assertEquals(17L, dto.getId());
        assertEquals("jane@example.com", dto.getEmail());
        assertEquals("Jane", dto.getFirstName());
        assertEquals("Doe", dto.getLastName());
        assertEquals("https://cdn.example.com/j.png", dto.getPhotoUrl());
        assertEquals("COACH", dto.getRole());
        assertEquals("PLAYER", dto.getAccountType());
        assertEquals(Boolean.TRUE, dto.getIsActive());
        assertEquals(Boolean.TRUE, dto.getEmailConfirmed());
        assertEquals(Boolean.FALSE, dto.getMustResetPassword());
        assertEquals(Boolean.FALSE, dto.getTwoFactorEnabled());
        assertEquals("JDOE01", dto.getUserTag());
        assertEquals("GOOGLE", dto.getAuthProvider());
        assertEquals(LocalDateTime.of(2026, 1, 1, 0, 0), dto.getCreatedAt());
    }

    @Test
    void toAdminUserDTO_nullEnumsMapToNullStrings() {
        // User.authProvider defaults to LOCAL via entity initializer — that's
        // the entity contract, so the DTO should reflect it.
        User u = User.builder()
                .id(1L)
                .email("x@x.com")
                .build();

        AdminUserDTO dto = userMapper.toAdminUserDTO(u);

        assertEquals(1L, dto.getId());
        assertNull(dto.getRole());
        assertNull(dto.getAccountType());
        assertEquals("LOCAL", dto.getAuthProvider());
    }
}
