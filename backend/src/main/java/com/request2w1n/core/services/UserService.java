package com.request2w1n.core.services;


import com.request2w1n.core.dto.UserCreateDto;
import com.request2w1n.core.dto.UserItemDto;
import com.request2w1n.core.exception.ApiException;
import com.request2w1n.core.mappers.UserMapper;
import com.request2w1n.core.models.User;
import com.request2w1n.core.models.enums.RoleType;
import com.request2w1n.core.repositories.UserRepository;
import com.request2w1n.core.security.PasswordService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Сервис пользователей на базе core-каркаса.
 * <p>
 * Здесь собран ровно нужный уровень доступа: READ + CREATE + DELETE.
 * Апдейт профиля в шаблоне не нужен — если понадобится, добавляется
 * {@code UpdatableMapper} в {@link UserMapper} и {@code UpdateService} в список наследования
 * (либо сразу {@code CRUDService}).
 */
@Transactional
@Service
public class UserService{

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final PasswordService passwordService;

    public UserService(
        UserRepository userRepository,
        UserMapper userMapper,
        PasswordService passwordService
    ) {
        this.userRepository = userRepository;
        this.userMapper = userMapper;
        this.passwordService = passwordService;
    }

    public UserItemDto toResponseDto(User entity) {
        return userMapper.toItemDto(entity);
    }

    // * ======================== CREATE ========================

    /**
     * Регистрация: роль всегда USER, пароль хешируется в {@link PasswordService}.
     * Возвращает DTO — как и базовый {@code create} из каркаса.
     */
    public UserItemDto create(UserCreateDto userCreateDto) {
        return userMapper.toItemDto(createEntity(userCreateDto));
    }

    /**
     * То же самое, но с сущностью на выходе — нужно слою авторизации (создание refresh-токена).
     */
    public User createEntity(UserCreateDto userCreateDto) {
        if (userRepository.existsByEmail(userCreateDto.email())) {
            throw ApiException.badRequest("Пользователь с таким email уже существует");
        }

        User user = userMapper.toEntity(userCreateDto);
        user.setPassword(passwordService.encode(userCreateDto.password()));
        user.setRole(RoleType.USER);

        return userRepository.save(user);
    }

    // * ======================== READ ========================

    @Transactional(readOnly = true)
    public User findByEmail(String email) {
        return userRepository.wrapOptionalOrThrow(
            userRepository.findByEmail(email),
            email,
            arg -> ApiException.notFound("Пользователь не найден с email: " + arg)
        );
    }

    @Transactional(readOnly = true)
    public boolean existsByEmail(String email) {
        return userRepository.existsByEmail(email);
    }

    @Transactional(readOnly = true)
    public User getUser(Long userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new IllegalStateException("Пользователь не найден: " + userId));
    }
}
