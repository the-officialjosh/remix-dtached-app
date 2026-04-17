package com.dtached.mapper;

import com.dtached.dto.AdminUserDTO;
import com.dtached.model.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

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
