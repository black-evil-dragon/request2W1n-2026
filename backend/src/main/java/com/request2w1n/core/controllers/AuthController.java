package com.request2w1n.core.controllers;


import com.request2w1n.core.dto.*;
import com.request2w1n.core.mappers.UserMapper;
import com.request2w1n.core.models.User;
import com.request2w1n.core.models.enums.RoleType;
import com.request2w1n.core.services.AuthService;
import com.request2w1n.core.utils.HttpUtil;
import com.request2w1n.core.utils.JWTUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;


/**
 * Авторизация по email/паролю: регистрация, вход, refresh, сессия и выход.
 * <p>
 * Контроллер возвращает чистые DTO — обёртки APIResponse удалены.
 * 2FA / LDAP / внешние провайдеры отсутствуют намеренно.
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final JWTUtil jwtUtil;

    private final UserMapper userMapper;


    /// # POST `/api/auth/signup`
    /// Регистрация пользователя (по `email`)
    ///
    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.OK)
    public AuthResponse signUp(
        @Valid @RequestBody UserCreateDto userCreateDto,
        HttpServletRequest request,
        HttpServletResponse response
    ) {
        // * Получаем данные пользователя
        String userIP = HttpUtil.getClientIp(request);

        // * Работаем с бизнес логикой
        User user = authService.signUpByEmail(userCreateDto);
        TokenPair tokens = authService.createTokens(user, userIP);
        RoleType role = user.getRole();

        // * Правки заголовков
        HttpUtil.setTokens(response, tokens);


        return new AuthResponse(
            userMapper.toItemDto(user),
            tokens.accessToken(),
            role
        );
    }


    /// # POST `/api/auth/signin`
    /// Вход пользователя (по `email` и паролю)
    ///
    @PostMapping("/signin")
    @ResponseStatus(HttpStatus.OK)
    public AuthResponse signIn(
        @Valid @RequestBody EmailLoginRequest loginRequest,
        HttpServletRequest request,
        HttpServletResponse response
    ) {
        // * Получаем данные пользователя
        String userIP = HttpUtil.getClientIp(request);

        // * Работаем с бизнес логикой
        User user = authService.signInByEmail(loginRequest);
        TokenPair tokens = authService.createTokens(user, userIP);
        RoleType role = user.getRole();

        // * Правки заголовков
        HttpUtil.setTokens(response, tokens);

        return new AuthResponse(
            userMapper.toItemDto(user),
            tokens.accessToken(),
            role
        );
    }


    /// # POST `/api/auth/refresh`
    /// Обновление токенов (ротация)
    ///
    /// ## Сценарий
    /// 1. Клиент присылает `refreshToken` в куке
    /// 2. Сервер:
    ///    - Проверяет валидность токена и привязку к `IP`
    ///    - Удаляет старый `refresh` (ротация)
    ///    - Генерирует новую пару токенов
    ///    - Устанавливает новый `refresh` в защищённую куку
    /// 3. Возвращает новый `accessToken`
    @PostMapping("/refresh")
    @ResponseStatus(HttpStatus.OK)
    public TokenResponse refresh(
        HttpServletRequest request,
        HttpServletResponse response
    ) {
        // * Получаем данные пользователя
        String oldRefreshToken = HttpUtil.getRefreshTokenOrException(request.getCookies());
        String userIp = HttpUtil.getClientIp(request);


        // * Работаем с бизнес логикой
        TokenPair tokens = authService.rotateTokens(oldRefreshToken, userIp);


        // * Правки заголовков
        HttpUtil.setTokens(response, tokens);


        return new TokenResponse(
            tokens.accessToken()
        );
    }


    /// # POST `/api/auth/session`
    /// Проверяет валидность refresh-токена из куки и возвращает данные пользователя.
    ///
    /// ## Сценарий
    /// 1. Клиент присылает `refreshToken` в куке
    /// 2. Сервер:
    ///     - Проверяет, существует ли и не отозван ли токен
    ///     - Проверяет соответствие `IP`
    ///     - Извлекает пользователя
    /// 3. Возвращает AuthResponse
    ///
    @PostMapping("/session")
    @ResponseStatus(HttpStatus.OK)
    public AuthResponse session(
        HttpServletRequest request
    ) {
        // * Получаем данные пользователя
        String refreshToken = HttpUtil.getRefreshTokenOrException(request.getCookies());
        String userIp = HttpUtil.getClientIp(request);


        // * Работаем с бизнес логикой
        User user = authService.signInByToken(refreshToken, userIp);
        UserItemDto userDto = userMapper.toItemDto(user);
        RoleType role = user.getRole();
        String accessToken = jwtUtil.createAccessToken(userDto, userIp, role);

        return new AuthResponse(
            userDto,
            accessToken,
            role
        );
    }


    /// # POST `/api/auth/signout`
    /// Выход из сессии: отзываем все refresh-токены пользователя и чистим куки.
    ///
    @PostMapping("/signout")
    @ResponseStatus(HttpStatus.OK)
    public void signOut(
        HttpServletRequest request,
        HttpServletResponse response
    ) {
        // * Получаем данные пользователя
        String oldRefreshToken = HttpUtil.getRefreshTokenFromCookie(request.getCookies());

        // * Удаляем куки
        HttpUtil.deleteCookieRefreshToken(response);

        // * Работаем с бизнес логикой
        authService.logout(oldRefreshToken);
    }
}
