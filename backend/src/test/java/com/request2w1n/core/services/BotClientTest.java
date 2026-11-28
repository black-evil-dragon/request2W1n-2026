package com.request2w1n.core.services;

import static org.junit.jupiter.api.Assertions.*;

import com.request2w1n.core.dto.bot.*;
import com.request2w1n.core.exception.ApiException;
import com.sun.net.httpserver.HttpServer;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

class BotClientTest {
    HttpServer server;
    ValidatorFactory validators;
    BotClient client;
    String response;
    int status;

    @BeforeEach
    void start() throws Exception {
        response = "{\"choiceId\":\"legal\",\"thinkMs\":700}";
        status = 200;
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(
                "/choose",
                exchange -> {
                    exchange.getRequestBody().readAllBytes();
                    byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().set("Content-Type", "application/json");
                    exchange.sendResponseHeaders(status, bytes.length);
                    try (var output = exchange.getResponseBody()) {
                        output.write(bytes);
                    }
                });
        server.start();
        validators = Validation.buildDefaultValidatorFactory();
        client =
                new BotClient(
                        RestClient.builder(),
                        validators.getValidator(),
                        "http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void stop() {
        server.stop(0);
        validators.close();
    }

    BotChoiceRequest position() {
        return new BotChoiceRequest(
                1, "MAX", "move", 0, 0, List.of(new BotOption("legal", 1, 0, 0, 1, 0, 0, 0, 0)));
    }

    @Test
    void acceptsOnlyAnOfferedLegalChoice() {
        assertEquals("legal", client.choose(position()).choiceId());
    }

    @Test
    void refusesAnInventedChoice() {
        response = "{\"choiceId\":\"forged\",\"thinkMs\":700}";
        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE,
                assertThrows(ApiException.class, () -> client.choose(position())).getStatus());
    }

    @Test
    void boundsThinkingDelay() {
        response = "{\"choiceId\":\"legal\",\"thinkMs\":900000}";
        assertEquals(1500, client.choose(position()).thinkMs());
    }

    @Test
    void translatesServiceFailureToUnavailable() {
        status = 500;
        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE,
                assertThrows(ApiException.class, () -> client.choose(position())).getStatus());
    }

    @Test
    void rejectsInvalidInputBeforeSendingIt() {
        var invalid = new BotChoiceRequest(1, "MAX", "move", 0, 0, List.of());
        assertEquals(
                HttpStatus.BAD_REQUEST,
                assertThrows(ApiException.class, () -> client.choose(invalid)).getStatus());
    }
}
