package com.request2w1n.core.security;


import com.request2w1n.core.dto.UserPrincipal;
import com.request2w1n.core.exception.ApiException;
import com.request2w1n.core.models.enums.RoleType;
import com.request2w1n.core.utils.HttpUtil;
import com.request2w1n.core.utils.JWTUtil;
import io.jsonwebtoken.ExpiredJwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;
import java.util.List;
import java.util.Set;

/**
 * Фильтр access-токена: читает `Authorization: Bearer ...`, кладёт {@link UserPrincipal}
 * в SecurityContext и пробрасывает исключения в GlobalExceptionHandler через HandlerExceptionResolver.
 * <p>
 * Если токена нет вовсе — запрос не ломаем: дальше решение принимает SecurityConfig (permitAll / authenticated).
 */
@RequiredArgsConstructor
public class AccessTokenFilter extends OncePerRequestFilter {

    private final JWTUtil jwtUtil;

    private final HandlerExceptionResolver resolver;

    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    private static final Set<String> ALLOWED_PATHS = Set.of(
        "/api/auth/**",

        // Документация
        "/docs/**",
        "/v3/api-docs/**",
        "/swagger-ui/**",
        "/swagger-resources/**"
    );

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();

        if (path == null || path.isBlank()) {
            path = request.getServletPath();
        }

        String finalPath = path;
        return ALLOWED_PATHS.stream()
            .anyMatch(pattern -> pathMatcher.match(pattern, finalPath));
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain chain
    ) throws ServletException, IOException {
        try {
            String token = HttpUtil.getAccessToken(request);

            // Токена нет — пропускаем дальше, решение примет SecurityConfig
            if (token == null) {
                String paramToken = request.getParameter("token");
                if (paramToken != null && !paramToken.isBlank()) {
                    token = paramToken;
                }
            }

            String roleStr;
            Long userId;

            try {
                if (token == null || token.isBlank()) {
                    chain.doFilter(request, response);
                    return;
                }
                roleStr = jwtUtil.getRoleFromToken(token);
                userId = jwtUtil.getUserIdFromToken(token);
            } catch (ExpiredJwtException error) {
                throw ApiException.unauthorized("Сессия истекла");
            }

            RoleType currentRole = RoleType.fromValue(roleStr);

            UserPrincipal userPrincipal = new UserPrincipal(
                userId, currentRole
            );

            // Создаем объект интерфейса для прав
            List<GrantedAuthority> authorities = List.of(
                new SimpleGrantedAuthority("ROLE_" + currentRole.name())
            );

            UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                    userPrincipal,
                    null,
                    authorities
                );

            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

            // Устанавливаем пользователя в контекст Spring
            SecurityContextHolder.getContext().setAuthentication(authentication);
            request.setAttribute("userId", userPrincipal.id());

            chain.doFilter(request, response);

        } catch (Exception e) {
            // Передаем исключение резолверу. А он найдет GlobalExceptionHandler
            // и отправит клиенту JSON
            org.springframework.web.servlet.ModelAndView result =
                resolver.resolveException(request, response, null, e);
            if (result == null) {
                throw e; // или отправить fallback-ответ
            }
        }
    }
}
