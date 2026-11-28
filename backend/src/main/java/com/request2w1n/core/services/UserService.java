package com.request2w1n.core.services;


import com.request2w1n.core.dto.UserCreateDto;
import com.request2w1n.core.exception.ApiException;
import com.request2w1n.core.mappers.UserMapper;
import com.request2w1n.core.models.User;
import com.request2w1n.core.models.enums.RoleType;
import com.request2w1n.core.repositories.UserRepository;
import com.request2w1n.core.security.PasswordService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    /**
     * Регистрация с ролью USER и хешированием пароля.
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

}
