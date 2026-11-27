package com.request2w1n.core.services;


import com.request2w1n.core.dto.UserItemDto;
import com.request2w1n.core.exception.ApiException;
import com.request2w1n.core.mappers.UserMapper;
import com.request2w1n.core.models.User;
import com.request2w1n.core.repositorues.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Тонкий слой «текущий пользователь»: нужен резолверу аргументов контроллера и фильтру доступа.
 * Держим отдельно, чтобы не раздувать CRUD-сервис и не тащить в него web-зависимости.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class CurrentUserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    public User getById(Long id) {
        return userRepository.findByIdOrThrow(
            id,
            userId -> ApiException.notFound("Пользователь не найден с id: " + userId)
        );
    }

    public UserItemDto getItemById(Long id) {
        return userMapper.toItemDto(getById(id));
    }

    public User getByEmail(String email) {
        return userRepository.findByEmail(email)
            .orElseThrow(() -> ApiException.notFound("Пользователь не найден с email: " + email));
    }
}
