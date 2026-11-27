package com.request2w1n.core.services;


import com.request2w1n.core.dto.EmailLoginRequest;
import com.request2w1n.core.dto.TokenPair;
import com.request2w1n.core.dto.UserCreateDto;
import com.request2w1n.core.exception.ApiException;
import com.request2w1n.core.models.RefreshToken;
import com.request2w1n.core.models.User;
import com.request2w1n.core.models.enums.RoleType;
import com.request2w1n.core.repositorues.UserRepository;
import com.request2w1n.core.security.PasswordService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


/**
 * Классическая авторизация по email и паролю.
 * <p>
 * 2FA, LDAP и прочие внешние способы входа удалены намеренно: только signup / signin / refresh / logout.
 */
@RequiredArgsConstructor
@Transactional
@Service
public class AuthService {

    private final PasswordService passwordService;

    private final RefreshTokenService tokenService;

    private final UserService userService;
    private final UserRepository userRepository;


    /**
     * Регистрация по email и паролю. Роль всегда USER.
     */
    public User signUpByEmail(UserCreateDto formData) {
        return userService.createEntity(formData);
    }


    /**
     * Вход по email и паролю. Неверная пара → 401.
     */
    public User signInByEmail(EmailLoginRequest loginRequest) {
        return userRepository.findByEmail(loginRequest.email())
            .filter(u -> passwordService.matches(loginRequest.password(), u.getPassword()))
            .orElseThrow(() -> ApiException.unauthorized("Неверный логин или пароль"));
    }


    public User signInByToken(String refreshToken, String userIp) {
        RefreshToken token = tokenService.findByTokenAndIP(refreshToken, userIp);

        return token.getUser();
    }


    public TokenPair createTokens(User user, String userIp) {
        return tokenService.create(user, userIp, user.getRole());
    }


    public TokenPair createTokens(User user, String userIp, RoleType role) {
        return tokenService.create(user, userIp, role);
    }


    public TokenPair rotateTokens(String oldRefreshToken, String userIp) {
        return tokenService.update(oldRefreshToken, userIp);
    }


    public void logout(String token) {
        tokenService.revokeAllRefreshTokens(token);
    }
}
