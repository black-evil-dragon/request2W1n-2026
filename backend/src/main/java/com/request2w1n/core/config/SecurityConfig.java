package com.request2w1n.core.config;


import com.request2w1n.core.security.AccessTokenFilter;
import com.request2w1n.core.security.CurrentUserArgumentResolver;
import com.request2w1n.core.security.RestAuthErrorHandler;
import com.request2w1n.core.utils.JWTUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.util.Arrays;
import java.util.List;


@Configuration
@RequiredArgsConstructor
@EnableMethodSecurity
public class SecurityConfig {

    private final JWTUtil jwtUtil;

    private final RestAuthErrorHandler restAuthErrorHandler;

    private final CurrentUserArgumentResolver currentUserArgumentResolver;

    private final HandlerExceptionResolver handlerExceptionResolver;

    @Value("${app.cors.allowed-origins:http://localhost:3000}")
    private String allowedOrigins;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }

    /**
     * CORS для фронтенда. Origin'ы задаются через `app.cors.allowed-origins` (через запятую).
     * allowCredentials = true обязателен: refresh-токен живёт в HttpOnly cookie.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(Arrays.stream(allowedOrigins.split(","))
            .map(String::trim)
            .filter(origin -> !origin.isEmpty())
            .toList());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setExposedHeaders(List.of("Authorization"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(Customizer.withDefaults())
            .csrf(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)

            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            // Единый формат ошибок 401/403
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint(restAuthErrorHandler)
                .accessDeniedHandler(restAuthErrorHandler)
            )

            // Правила доступа
            .authorizeHttpRequests(auth -> auth

                // Регистрация, вход, refresh, выход — доступны без токена
                .requestMatchers("/api/auth/**").permitAll()

                // Админские эндпоинты
                .requestMatchers("/api/admin/**").hasRole("ADMIN")

                .requestMatchers("/docs", "/docs/**", "/v3/api-docs/**", "/swagger-ui/**").permitAll()

                .anyRequest().authenticated() // Остальное защищаем
            )
            .addFilterBefore(
                new AccessTokenFilter(jwtUtil, handlerExceptionResolver),
                UsernamePasswordAuthenticationFilter.class
            );

        return http.build();
    }
}
