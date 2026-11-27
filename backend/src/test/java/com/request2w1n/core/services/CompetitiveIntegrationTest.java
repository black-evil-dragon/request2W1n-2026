package com.request2w1n.core.services;

import static org.junit.jupiter.api.Assertions.*;

import com.request2w1n.core.dto.*;
import com.request2w1n.core.exception.ApiException;
import com.request2w1n.core.game.*;
import com.request2w1n.core.game.RankedGameResult.FinishReason;
import com.request2w1n.core.models.enums.RankedMatchStatus;
import com.request2w1n.core.repositorues.*;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("competitive-test")
@Import(CompetitiveIntegrationTest.Config.class)
class CompetitiveIntegrationTest {
    @Autowired RankedQueueService queue;
    @Autowired RankedResultService results;
    @Autowired PlayerRatingService ratings;
    @Autowired PlayerRatingRepository ratingRepository;
    @Autowired RankedMatchRepository matches;
    @Autowired RankedTicketRepository tickets;
    @Autowired AuthService auth;
    @Autowired JdbcTemplate jdbc;
    @Autowired MutableClock clock;
    @Autowired GameFixture game;
    @Autowired ObjectMapper json;
    @LocalServerPort int port;
    final HttpClient http = HttpClient.newHttpClient();

    @BeforeEach
    void reset() {
        jdbc.update("delete from ranked_ticket");
        jdbc.update("delete from ranked_match");
        jdbc.update("delete from player_rating");
        jdbc.update("delete from refresh_token");
        jdbc.update("delete from users");
        jdbc.update("update ranked_queue_lock set next_position=0,front_position=0");
        clock.now = Instant.parse("2026-11-28T00:00:00Z");
        game.reservations.clear();
        game.started.clear();
        game.failStart = false;
    }

    Long user(String name) {
        return auth.signUpByEmail(new UserCreateDto(name + "@example.test", "StrongTest123!"))
                .getId();
    }

    RankedStateDto start(Long a, Long b) {
        queue.search(a);
        var found = queue.search(b);
        queue.respond(a, found.matchId(), true);
        return queue.respond(b, found.matchId(), true);
    }

    RankedGameResult result(RankedStateDto active, Long winner) {
        return new RankedGameResult(active.matchId(), winner, null, 5, 1, FinishReason.SURRENDER);
    }

    @Test
    void newUserHasHidden1000AndExistingAuthStillWorks() throws Exception {
        var response =
                http.send(
                        HttpRequest.newBuilder(
                                        URI.create("http://127.0.0.1:" + port + "/api/auth/signup"))
                                .header("Content-Type", "application/json")
                                .POST(
                                        HttpRequest.BodyPublishers.ofString(
                                                "{\"email\":\"real@example.test\",\"password\":\"StrongTest123!\"}"))
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        var body = json.readTree(response.body());
        String token = body.path("token").asString();
        Long id = body.path("user").path("id").asLong();
        var profile =
                http.send(
                        HttpRequest.newBuilder(
                                        URI.create(
                                                "http://127.0.0.1:" + port + "/api/profile/rating"))
                                .header("Authorization", "Bearer " + token)
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        assertEquals(200, profile.statusCode());
        assertTrue(json.readTree(profile.body()).path("rating").isNull());
        assertEquals(1000, ratingRepository.findById(id).orElseThrow().getRating());
        assertEquals(
                401,
                http.send(
                                HttpRequest.newBuilder(
                                                URI.create(
                                                        "http://127.0.0.1:"
                                                                + port
                                                                + "/api/profile/rating"))
                                        .build(),
                                HttpResponse.BodyHandlers.ofString())
                        .statusCode());
    }

    @Test
    void startsOnlyAfterBothAcceptAndReservesOneCanonicalRoom() {
        Long a = user("a"), b = user("b");
        assertEquals("SEARCHING", queue.search(a).status());
        var found = queue.search(b);
        assertTrue(game.started.isEmpty());
        assertEquals("FOUND", queue.respond(a, found.matchId(), true).status());
        var active = queue.respond(b, found.matchId(), true);
        assertEquals("ACTIVE", active.status());
        assertEquals(active.roomId(), queue.state(a).roomId());
        assertEquals(1, game.started.size());
        assertEquals(1, game.reservations.size());
        assertEquals(10, game.started.get(active.roomId()).boardSize());
        assertEquals(5, game.started.get(active.roomId()).timeMinutes());
        assertEquals(active.roomId(), queue.search(a).roomId());
    }

    @Test
    void declineBlocksOnlyDeclinerAndReturnsOtherToFront() {
        Long a = user("a"), b = user("b"), c = user("c");
        queue.search(a);
        var found = queue.search(b);
        queue.search(c);
        assertEquals("COOLDOWN", queue.respond(b, found.matchId(), false).status());
        var state = queue.state(a);
        assertEquals("FOUND", state.status());
        assertEquals(c, state.opponentId());
        assertThrows(ApiException.class, () -> queue.search(b));
        clock.advance(30);
        assertEquals("SEARCHING", queue.search(b).status());
        assertEquals(0, ratings.profile(a).played());
    }

    @Test
    void acceptedPlayerSurvivesOpponentTimeout() {
        Long a = user("a"), b = user("b");
        queue.search(a);
        var found = queue.search(b);
        queue.respond(a, found.matchId(), true);
        clock.advance(21);
        queue.tick();
        assertEquals("SEARCHING", queue.state(a).status());
        assertEquals(1, queue.state(a).position());
        assertEquals(
                29, Duration.between(clock.instant(), queue.state(b).blockedUntil()).toSeconds());
    }

    @Test
    void unansweredProposalPenalizesBothButCancelSearchDoesNot() {
        Long a = user("a"), b = user("b");
        queue.search(a);
        queue.cancel(a);
        assertEquals("SEARCHING", queue.search(a).status());
        queue.search(b);
        clock.advance(20);
        queue.tick();
        assertEquals("COOLDOWN", queue.state(a).status());
        assertEquals("COOLDOWN", queue.state(b).status());
    }

    @Test
    void staleQueueEntriesExpireWithoutARecordedGame() {
        Long a = user("a");
        queue.search(a);
        clock.advance(31);
        queue.tick();
        assertEquals("IDLE", queue.state(a).status());
        assertTrue(game.reservations.isEmpty());
        assertEquals(0, ratings.profile(a).played());
    }

    @Test
    void thirdCompletedGameRevealsRatingAndHistoryDeltas() {
        Long a = user("a"), b = user("b");
        for (int i = 1; i <= 3; i++) {
            var active = start(a, b);
            results.complete(result(active, a));
            var profile = ratings.profile(a);
            assertEquals(i, profile.played());
            assertEquals(i < 3, profile.calibrating());
            assertEquals(i < 3, profile.rating() == null);
            assertEquals(i < 3, ratings.history(a, 0).getFirst().ratingDelta() == null);
        }
        assertTrue(ratings.profile(a).rating() > 1000);
        assertTrue(ratings.profile(b).rating() < 1000);
    }

    @Test
    void abandonIsLossEvenWithGreaterTerritory() {
        Long a = user("a"), b = user("b");
        var active = start(a, b);
        assertTrue(
                results.complete(
                        new RankedGameResult(
                                active.matchId(), b, a, 30, 1, FinishReason.ABANDONED)));
        assertEquals("ABANDONED", ratings.history(a, 0).getFirst().result());
        assertEquals("WIN", ratings.history(b, 0).getFirst().result());
        assertTrue(ratingRepository.findById(a).orElseThrow().getRating() < 1000);
    }

    @Test
    void duplicateAndConcurrentResultsDoNotCountTwice() throws Exception {
        Long a = user("a"), b = user("b");
        var result = result(start(a, b), a);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var one = pool.submit(() -> results.complete(result));
            var two = pool.submit(() -> results.complete(result));
            assertNotEquals(one.get(10, TimeUnit.SECONDS), two.get(10, TimeUnit.SECONDS));
        }
        assertEquals(1, ratings.profile(a).played());
        assertEquals(1, ratings.profile(b).played());
        assertThrows(
                ApiException.class,
                () ->
                        results.complete(
                                new RankedGameResult(
                                        result.matchId(), b, null, 5, 1, FinishReason.SURRENDER)));
    }

    @Test
    void drawCountsForCalibrationButChangesNoRating() {
        Long a = user("a"), b = user("b");
        var active = start(a, b);
        results.complete(
                new RankedGameResult(active.matchId(), null, null, 3, 3, FinishReason.DRAW));
        assertEquals(1000, ratingRepository.findById(a).orElseThrow().getRating());
        assertEquals(1, ratings.profile(a).played());
    }

    @Test
    void ratingDifferenceUsesStartSnapshot() {
        Long a = user("a"), b = user("b");
        ratings.profile(a);
        ratings.profile(b);
        jdbc.update("update player_rating set rating=1400 where user_id=?", b);
        var active = start(a, b);
        jdbc.update("update player_rating set rating=5000 where user_id=?", b);
        results.complete(result(active, a));
        assertEquals(
                1000 + RatingFormula.winnerGain(1000, 1400, 5, 1),
                ratingRepository.findById(a).orElseThrow().getRating());
    }

    @Test
    void cannotRespondForAnotherPlayerOrForgeScores() {
        Long a = user("a"), b = user("b"), c = user("c");
        queue.search(a);
        var found = queue.search(b);
        assertThrows(ApiException.class, () -> queue.respond(c, found.matchId(), true));
        assertThrows(ApiException.class, () -> results.complete(result(found, a)));
        queue.respond(a, found.matchId(), true);
        var active = queue.respond(b, found.matchId(), true);
        assertThrows(
                ApiException.class,
                () ->
                        results.complete(
                                new RankedGameResult(
                                        active.matchId(), c, null, 2, 1, FinishReason.SURRENDER)));
        assertThrows(
                ApiException.class,
                () ->
                        results.complete(
                                new RankedGameResult(
                                        active.matchId(),
                                        a,
                                        null,
                                        Double.NaN,
                                        1,
                                        FinishReason.TERRITORY)));
        assertThrows(
                ApiException.class,
                () ->
                        results.complete(
                                new RankedGameResult(
                                        active.matchId(), a, a, 2, 1, FinishReason.ABANDONED)));
        assertEquals(0, ratings.profile(a).played());
    }

    @Test
    void gatewayFailureRollsBackAcceptanceAndDoesNotChangeRatings() {
        Long a = user("a"), b = user("b");
        queue.search(a);
        var found = queue.search(b);
        queue.respond(a, found.matchId(), true);
        game.failStart = true;
        assertThrows(IllegalStateException.class, () -> queue.respond(b, found.matchId(), true));
        assertEquals(
                RankedMatchStatus.AWAITING_ACCEPTANCE,
                matches.findById(found.matchId()).orElseThrow().getStatus());
        assertFalse(queue.state(b).accepted());
        assertEquals(0, ratings.profile(a).played());
    }

    @Test
    void concurrentSearchDoesNotCreateDuplicateTicketsOrMatches() throws Exception {
        Long a = user("a"), b = user("b");
        try (var pool = Executors.newFixedThreadPool(4)) {
            var tasks =
                    List.<Callable<RankedStateDto>>of(
                            () -> queue.search(a),
                            () -> queue.search(a),
                            () -> queue.search(b),
                            () -> queue.search(b));
            for (var future : pool.invokeAll(tasks)) future.get(10, TimeUnit.SECONDS);
        }
        assertEquals(2, tickets.count());
        assertEquals(1, matches.count());
    }

    @TestConfiguration
    static class Config {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock();
        }

        @Bean
        GameFixture fixture() {
            return new GameFixture();
        }
    }

    static class MutableClock extends Clock {
        volatile Instant now = Instant.parse("2026-11-28T00:00:00Z");

        void advance(long seconds) {
            now = now.plusSeconds(seconds);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    static class GameFixture implements RankedGameGateway {
        final Map<UUID, Long> reservations = new ConcurrentHashMap<>();
        final Map<UUID, RankedGameStart> started = new ConcurrentHashMap<>();
        boolean failStart;

        public void reserve(UUID roomId, Long ownerId) {
            reservations.putIfAbsent(roomId, ownerId);
        }

        public void start(RankedGameStart match) {
            if (failStart) throw new IllegalStateException("Fixture game start failed");
            started.putIfAbsent(match.roomId(), match);
        }

        public void discard(UUID roomId) {
            reservations.remove(roomId);
        }
    }
}
