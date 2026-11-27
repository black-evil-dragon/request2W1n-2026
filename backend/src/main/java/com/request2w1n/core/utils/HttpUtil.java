package com.request2w1n.core.utils;


import com.request2w1n.core.config.CookieConfig;
import com.request2w1n.core.dto.TokenPair;
import com.request2w1n.core.exception.ApiException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import static com.request2w1n.core.constants.AuthConstants.*;


/**
 * Работа с cookies и заголовком Authorization: Bearer.
 * <p>
 * Access-токен уходит в заголовок ответа, refresh-токен — в HttpOnly cookie.
 */
@Component
public class HttpUtil {

    private static boolean secure;
    private static String sameSite;

    @Autowired
    public void init(CookieConfig properties) {
        HttpUtil.secure = properties.isSecure();
        HttpUtil.sameSite = properties.getSameSite();
    }

    public static String getClientIp(HttpServletRequest request) {
        String xfHeader = request.getHeader("X-Forwarded-For");
        if (xfHeader == null || xfHeader.isEmpty() || "unknown".equalsIgnoreCase(xfHeader)) {
            return request.getRemoteAddr();
        }
        return xfHeader.split(",")[0].trim(); // trim() на случай пробелов после запятой
    }


    public static String getValueFromCookie(Cookie[] cookies, String key) {
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (cookie.getName().equals(key)) {
                    return cookie.getValue();
                }
            }
        }
        return null;
    }


    // * TOKENS UTILS

    public static void setTokens(HttpServletResponse httpResponse, TokenPair tokens) {
        setCookieRefreshToken(httpResponse, tokens.refreshToken());
        setHeaderAccessToken(httpResponse, tokens.accessToken());
    }


    // * REFRESH TOKEN

    public static void setCookieRefreshToken(HttpServletResponse httpResponse, String refreshToken) {
        ResponseCookie refreshCookie = ResponseCookie.from(REFRESH_COOKIE_NAME, refreshToken)
            .httpOnly(true)
            .secure(secure)
            .path("/")
            .maxAge(REFRESH_TOKEN_EXPIRATION)
            .sameSite(sameSite)
            .build();
        httpResponse.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.toString());


        ResponseCookie statusCookie = ResponseCookie.from(LOGGED_IN_COOKIE_NAME, "true")
            .path("/")
            .maxAge(REFRESH_TOKEN_EXPIRATION)
            .sameSite(sameSite)
            .build();
        httpResponse.addHeader(HttpHeaders.SET_COOKIE, statusCookie.toString());
    }

    public static String getRefreshTokenFromCookie(Cookie[] cookies) {
        return getValueFromCookie(cookies, REFRESH_COOKIE_NAME);
    }

    public static String getRefreshTokenOrException(Cookie[] cookies) {
        String token = getValueFromCookie(cookies, REFRESH_COOKIE_NAME);

        if (token == null) {
            throw ApiException.unauthorized("Refresh токен не передан");
        }

        return token;
    }


    public static void deleteCookieRefreshToken(HttpServletResponse httpResponse) {
        ResponseCookie deleteCookie = ResponseCookie.from(REFRESH_COOKIE_NAME, "")
            .httpOnly(true)
            .secure(secure)
            .path("/")
            .maxAge(0)
            .sameSite(sameSite)
            .build();
        httpResponse.addHeader(HttpHeaders.SET_COOKIE, deleteCookie.toString());

        ResponseCookie statusCookie = ResponseCookie.from(LOGGED_IN_COOKIE_NAME, "false")
            .path("/")
            .maxAge(0)
            .sameSite(sameSite)
            .build();

        httpResponse.addHeader(HttpHeaders.SET_COOKIE, statusCookie.toString());
    }


    // * ACCESS TOKEN

    public static String getHeaderAccessToken(String authHeader) {
        if (authHeader != null && authHeader.startsWith(BEARER_PREFIX)) {
            return authHeader.substring(BEARER_PREFIX.length());
        }
        return null;
    }

    public static String getAccessTokenOrException(HttpServletRequest request) {
        String accessToken = HttpUtil.getHeaderAccessToken(request.getHeader(HttpHeaders.AUTHORIZATION));

        if (accessToken == null) {
            throw ApiException.unauthorized("Токен не предоставлен");
        }

        return accessToken;
    }

    public static String getAccessToken(HttpServletRequest request) {
        return HttpUtil.getHeaderAccessToken(request.getHeader(HttpHeaders.AUTHORIZATION));
    }

    public static void setHeaderAccessToken(HttpServletResponse httpResponse, String accessToken) {
        httpResponse.setHeader(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + accessToken);
    }
}
