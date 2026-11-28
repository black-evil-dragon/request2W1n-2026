package com.request2w1n.bot;

import static org.junit.jupiter.api.Assertions.*;

import com.request2w1n.bot.dto.*;
import com.request2w1n.bot.services.BotStrategy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.*;
import java.util.List;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class BotServiceTest {
    @Autowired BotStrategy strategy;
    @Autowired ObjectMapper json;
    @LocalServerPort int port;
    final HttpClient http = HttpClient.newHttpClient();

    BotOption option(String id, double gain, double removed, double threat, int friendly) {
        return new BotOption(id, gain, removed, threat, friendly, 0, 0, 0, 0);
    }

    BotDecision choose(BotOption... options) {
        return strategy.choose(new BotChoiceRequest(42, "MAX", "move", 0, 0, List.of(options)));
    }

    HttpResponse<String> post(String json) throws Exception {
        return http.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/choose"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(json))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void capturesTerritory() {
        assertEquals(
                "capture",
                choose(option("far", 0, 0, 0, 0), option("capture", .5, 0, 0, 1)).choiceId());
    }

    @Test
    void valuesCapturedEnemyTerritory() {
        assertEquals(
                "enclose",
                choose(option("grow", 1, 0, 0, 1), option("enclose", 0, 2, 0, 0)).choiceId());
    }

    @Test
    void blocksDangerousThreats() {
        assertEquals(
                "block",
                choose(option("grow", 0, 0, 0, 2), option("block", 0, 0, 4, 0)).choiceId());
    }

    @Test
    void growsConnectedPoints() {
        assertEquals(
                "grow", choose(option("far", 0, 0, 0, 0), option("grow", 0, 0, 0, 2)).choiceId());
    }

    @Test
    void repeatsDecisionAndProducesBoundedDelay() {
        var first = choose(option("a", 0, 0, 0, 1), option("b", 0, 0, 0, 1));
        assertEquals(first, choose(option("a", 0, 0, 0, 1), option("b", 0, 0, 0, 1)));
        assertTrue(first.thinkMs() >= 300 && first.thinkMs() <= 1500);
    }

    @Test
    void difficultyChangesTheDecision() {
        var options = List.of(option("grow", 0, 0, 0, 2), option("block", 0, 0, 2, 0));
        assertEquals("grow", strategy.choose(new BotChoiceRequest(7, "MEDIUM", "move", 0, 0, options)).choiceId());
        assertEquals("block", strategy.choose(new BotChoiceRequest(7, "MAX", "move", 0, 0, options)).choiceId());
        var results = java.util.stream.LongStream.range(0, 64)
                .map(seed -> seed * 1009)
                .mapToObj(seed -> strategy.choose(new BotChoiceRequest(seed, "EASY", "move", 0, 0, options)).choiceId())
                .distinct().toList();
        assertTrue(results.containsAll(List.of("grow", "block")));
    }

    @Test
    void respondsToFinishOffer() {
        var options = List.of(option("accept", 0, 0, 0, 0), option("decline", 0, 0, 0, 0));
        assertEquals(
                "accept",
                strategy.choose(new BotChoiceRequest(1, "MAX", "offer", 4, 2, options)).choiceId());
        assertEquals(
                "decline",
                strategy.choose(new BotChoiceRequest(1, "MAX", "offer", 1, 2, options)).choiceId());
    }

    @Test
    void validatesHttpContract() throws Exception {
        var good =
                post(
                        json.writeValueAsString(
                                new BotChoiceRequest(
                                        42, "MAX", "move", 0, 0, List.of(option("legal", 1, 0, 0, 0)))));
        assertEquals(200, good.statusCode());
        assertTrue(good.body().contains("legal"));
        assertEquals(
                400,
                post(json.writeValueAsString(new BotChoiceRequest(42, "MAX", "move", 0, 0, List.of())))
                        .statusCode());
        assertEquals(
                400,
                post(json.writeValueAsString(
                                new BotChoiceRequest(
                                        42, "MAX", "move", 0, 0, List.of(option("x", -1, 0, 0, 0)))))
                        .statusCode());
        assertEquals(
                400,
                post(json.writeValueAsString(
                                new BotChoiceRequest(
                                        42,
                                        "MAX", "move",
                                        0,
                                        0,
                                        List.of(option("x", 0, 0, 0, 0), option("x", 0, 0, 0, 0)))))
                        .statusCode());
    }

    @Test
    void exposesHealthProtocol() throws Exception {
        var response =
                http.send(
                        HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/health"))
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("request2w1n-bot"));
    }
}
