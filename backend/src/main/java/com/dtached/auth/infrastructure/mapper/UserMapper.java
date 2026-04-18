package com.dtached.auth.infrastructure.mapper;

import com.dtached.admin.api.response.AdminUserDTO;
import com.dtached.auth.domain.entity.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;
import com.dtached.team.infrastructure.mapper.StaffMapper;
import com.dtached.team.infrastructure.mapper.TeamMapper;
import com.dtached.player.infrastructure.mapper.PlayerMapper;

/**
 * MapStruct mapper for User → admin-facing DTOs.
 *
 * <p>Replaces the legacy {@code AdminUserDTO.from(User)} static factory so
 * User projection conventions align with the rest of the mapper family
 * ({@link TeamMapper}, {@link PlayerMapper}, {@link StaffMapper}).
 */
@Mapper(componentModel = "spring")
public interface UserMapper {

    @Mapping(target = "role", expression = "java(user.getRole() != null ? user.getRole().name() : null)")
    @Mapping(target = "accountType", expression = "java(user.getAccountType() != null ? user.getAccountType().name() : null)")
    @Mapping(target = "authProvider", expression = "java(user.getAuthProvider() != null ? user.getAuthProvider().name() : null)")
    AdminUserDTO toAdminUserDTO(User user);

    List<AdminUserDTO> toAdminUserDTOList(List<User> users);
}
