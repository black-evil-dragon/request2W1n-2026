package com.request2w1n.core.utils;


import com.request2w1n.core.constants.AuthConstants;
import com.request2w1n.core.constants.TypeToken;
import com.request2w1n.core.dto.UserItemDto;
import com.request2w1n.core.models.enums.RoleType;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

@Component
public class JWTUtil {

    private final SecretKey key;
    private static final Duration ACCESS_TIME = AuthConstants.ACCESS_TOKEN_EXPIRATION;
    private static final Duration REFRESH_TIME = AuthConstants.REFRESH_TOKEN_EXPIRATION;


    public JWTUtil(@Value("${jwt.secret}") String secretString) {
        this.key = Keys.hmacShaKeyFor(secretString.getBytes(StandardCharsets.UTF_8));
    }


    // * Создание access и refresh токенов

    /**
     * Refresh-токен — случайная 256-битная строка (не JWT).
     * В БД хранится только её SHA-256 хеш.
     */
    public String createRefreshToken() {
        SecureRandom random = new SecureRandom();
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String createAccessToken(UserItemDto userDto, String ipAddress, RoleType role) {
        JwtBuilder builder = Jwts.builder()
            .claim("type", String.valueOf(TypeToken.ACCESS))
            .claim("ip", ipAddress)
            .claim("id", userDto.id())
            .claim("role", role.name())
            .issuedAt(new Date())
            .expiration(Date.from(
                    Instant.now().plus(ACCESS_TIME)
                )
            )
            .signWith(key);
        return builder.compact();
    }


    // * Вспомогательные методы для получения данных из токена
    private Claims extractAllClaims(String token) {
        return Jwts.parser()
            .verifyWith(key)
            .build()
            .parseSignedClaims(token)
            .getPayload();
    }

    public Long getUserIdFromToken(String token) {
        return extractAllClaims(token).get("id", Long.class);
    }

    public String getRoleFromToken(String token) {
        return extractAllClaims(token).get("role", String.class);
    }

    public String getIpFromToken(String token) {
        return extractAllClaims(token).get("ip", String.class);
    }

    public boolean isExpired(String token) {
        return extractAllClaims(token).getExpiration().before(new Date());
    }
}
