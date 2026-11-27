package com.request2w1n.core.services;


import com.request2w1n.core.dto.TokenPair;
import com.request2w1n.core.dto.UserItemDto;
import com.request2w1n.core.exception.ApiException;
import com.request2w1n.core.mappers.UserMapper;
import com.request2w1n.core.models.RefreshToken;
import com.request2w1n.core.models.User;
import com.request2w1n.core.models.enums.RoleType;
import com.request2w1n.core.repositories.RefreshTokenRepository;
import com.request2w1n.core.utils.JWTUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;


@Service
@RequiredArgsConstructor
@Transactional
public class RefreshTokenService {

    private static final String HASH_ALGORITHM = "SHA-256";

    private final RefreshTokenRepository repository;
    private final JWTUtil jwtUtil;
    private final UserMapper userMapper;


    // * ======================== READ ========================
    @Transactional(readOnly = true)
    public RefreshToken findByToken(String token) {
        return repository.findByTokenHash(hashToken(token)).orElse(null);
    }

    @Transactional(readOnly = true)
    public RefreshToken findByTokenAndIP(String token, String userIp) {
        return repository.findByTokenHashAndIpAddressAndIsActiveTrueAndExpiresAtAfter(hashToken(token), userIp, Instant.now())
            .orElseThrow(() -> ApiException.unauthorized("Активная сессия не найдена"));
    }


    // * ======================== CREATE ========================
    @Transactional
    public TokenPair create(User user, String userIp, RoleType role) {
        UserItemDto userDto = userMapper.toItemDto(user);
        String token = jwtUtil.createRefreshToken();
        String tokenHash = hashToken(token);

        RefreshToken refreshToken = new RefreshToken(
            tokenHash,
            user,
            role,
            userIp
        );

        repository.save(refreshToken);

        return new TokenPair(
            jwtUtil.createAccessToken(userDto, userIp, refreshToken.getRole()),
            token
        );
    }


    // * ======================== UPDATE ========================
    @Transactional
    public TokenPair update(String oldRefreshToken, String userIp) {
        // Собираем информацию по старому токену
        String hash = hashToken(oldRefreshToken);
        Instant now = Instant.now();

        // Ищем старый токен
        RefreshToken RefreshToken = repository
            .findByTokenHashAndIpAddressAndIsActiveTrueAndExpiresAtAfter(hash, userIp, now)
            .orElseThrow(() -> ApiException.unauthorized("Активная сессия не найдена"));

        RoleType role = RefreshToken.getRole();
        User user = RefreshToken.getUser();

        // Деактивируем (ротация)
        repository.delete(RefreshToken);

        // Создаем новый токен
        UserItemDto userDto = userMapper.toItemDto(user);

        String newToken = jwtUtil.createRefreshToken();
        String newHash = hashToken(newToken);

        RefreshToken newTokenEntity = new RefreshToken(
            newHash,
            user,
            role,
            userIp
        );

        repository.save(newTokenEntity);

        // Возвращаем новые токены
        return new TokenPair(
            jwtUtil.createAccessToken(userDto, userIp, newTokenEntity.getRole()),
            newToken
        );
    }


    // * ======================== DELETE ========================
    @Transactional
    public void delete(String refreshToken) {
        if (refreshToken != null && !refreshToken.isEmpty()) {
            repository.deleteByTokenHash(hashToken(refreshToken));
        }
    }


    @Transactional
    public void revokeAllRefreshTokens(Long userId) {
        repository.deleteAllByUserId(userId);
    }

    @Transactional
    public void revokeAllRefreshTokens(String token) {
        RefreshToken RefreshToken = findByToken(token);
        if (RefreshToken != null) {
            repository.deleteAllByUserId(RefreshToken.getUser().getId());
        }
    }


    // * ======================== UTILS ========================
    public static String hashToken(String token) {
        try {
            byte[] hashedBytes = MessageDigest.getInstance(HASH_ALGORITHM).digest(
                token.getBytes(StandardCharsets.UTF_8)
            );
            return Base64.getEncoder().encodeToString(hashedBytes);
        } catch (NoSuchAlgorithmException e) {
            // Это никогда не должно случиться, но обработать нужно
            throw new IllegalStateException("SHA-256 алгоритм недоступен", e);
        }
    }
}

