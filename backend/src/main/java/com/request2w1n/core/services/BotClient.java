package com.request2w1n.core.services;

import com.request2w1n.core.dto.bot.*;
import com.request2w1n.core.exception.ApiException;

import jakarta.validation.Validator;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;

/** Вызывается только игровым движком. Публичного API для выполнения ходов за бота нет. */
@Service
public class BotClient {
    private final RestClient client;
    private final Validator validator;

    public BotClient(
            RestClient.Builder builder,
            Validator validator,
            @Value("${app.bot.url:http://127.0.0.1:8091}") String url) {
        var factory =
                new JdkClientHttpRequestFactory(
                        HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.client = builder.baseUrl(url).requestFactory(factory).build();
        this.validator = validator;
    }

    public BotDecision choose(BotChoiceRequest position) {
        if (!validator.validate(position).isEmpty())
            throw ApiException.badRequest("Некорректная позиция бота");
        try {
            BotDecision answer =
                    client.post().uri("/choose").body(position).retrieve().body(BotDecision.class);
            if (answer == null
                    || position.options().stream()
                            .noneMatch(o -> o.id().equals(answer.choiceId()))) {
                throw unavailable();
            }
            return new BotDecision(answer.choiceId(), Math.clamp(answer.thinkMs(), 300, 1500));
        } catch (RestClientException error) {
            throw unavailable();
        }
    }

    private ApiException unavailable() {
        return new ApiException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "BOT_UNAVAILABLE",
                "Компьютерный соперник временно недоступен");
    }
}
