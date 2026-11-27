package com.request2w1n.core.mappers;

import com.request2w1n.core.dto.UserCreateDto;
import com.request2w1n.core.dto.UserItemDto;
import com.request2w1n.core.dto.UserMinDto;
import com.request2w1n.core.models.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

/**
 * Маппер пользователя на базе core-мапперов (Creatable + Data).
 * <p>
 * Поле password из DTO в сущность НЕ мапится: пароль кодируется в сервисе через PasswordService.
 */
@Mapper(
    config = GlobalMapperConfig.class,
    unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface UserMapper extends
    CreatableMapper<User, UserCreateDto>,
    DataMapper<User, UserItemDto, UserItemDto, UserMinDto> {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "password", ignore = true)
    @Mapping(target = "role", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Override
    User toEntity(UserCreateDto createDto);

    @Override
    UserItemDto toItemDto(User entity);

    @Override
    UserItemDto toDetailDto(User entity);

    @Override
    UserMinDto toMinDto(User entity);
}
