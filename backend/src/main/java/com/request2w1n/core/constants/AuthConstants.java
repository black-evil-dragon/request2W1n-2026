package com.request2w1n.core.constants;

import java.time.Duration;

public final class AuthConstants {
    private AuthConstants() {} // Запрещаем создание экземпляров
    public static final Duration ACCESS_TOKEN_EXPIRATION =
        Duration.ofMinutes(15);
    public static final Duration REFRESH_TOKEN_EXPIRATION =
        Duration.ofDays(20);
    // * Cookie names
    public static final String REFRESH_COOKIE_NAME = "refreshToken";
    public static final String LOGGED_IN_COOKIE_NAME = "isLoggedIn";
    // * Header
    public static final String BEARER_PREFIX = "Bearer ";
}
