package com.request2w1n.core.controllers;

import com.request2w1n.core.dto.*;
import com.request2w1n.core.dto.bot.BotDemoResponse;
import com.request2w1n.core.dto.bot.BotTurnResponse;
import com.request2w1n.core.models.enums.BotDifficulty;
import jakarta.validation.constraints.NotNull;
import com.request2w1n.core.services.GameService;
import com.request2w1n.core.services.GameQueryService;
import com.request2w1n.core.services.GameSseService;
import com.request2w1n.core.exception.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * REST-API игры «Точки».
 * <p>
 */
@RestController
@RequestMapping("/api/games")
@RequiredArgsConstructor
@Validated
public class GameController {

    private final GameService gameService;
    private final GameQueryService gameQueryService;
    private final GameSseService gameSseService;

    @GetMapping("/history")
    public GameHistoryPage history(
            @RequestParam(defaultValue = "0") @Min(0) @Max(1000000) int page,
            @AuthenticationPrincipal UserPrincipal principal) {
        return gameQueryService.history(principal.id(), page);
    }

    /// # GET `/api/games?status=WAITING&mode=ONLINE&size=10&mine=true&page=0&limit=50`
    @GetMapping
    public List<GameStateResponse> list(@Valid @ModelAttribute GameFilter filter,
        @RequestParam(defaultValue = "false") boolean mine,
        @RequestParam(defaultValue = "0") @Min(0) @Max(1000000) int page,
        @RequestParam(defaultValue = "50") @Min(1) @Max(100) int limit,
        @AuthenticationPrincipal UserPrincipal principal) {
        if (mine && filter.playerId() != null && !filter.playerId().equals(principal.id())) {
            throw ApiException.badRequest("mine и playerId указывают разных игроков");
        }
        GameFilter effectiveFilter = mine
            ? new GameFilter(filter.status(), filter.mode(), filter.size(), principal.id()) : filter;
        return gameQueryService.list(effectiveFilter, page, limit);
    }

    /// # POST `/api/games`
    /// Создать партию: `{"size": 10, "mode": "LOCAL"}` или `"ONLINE"`.
    @PostMapping
    @ResponseStatus(HttpStatus.OK)
    public GameStateResponse create(
        @Valid @RequestBody CreateGameRequest request,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return gameService.create(request, principal.id());
    }

    /// # GET `/api/games/waiting`
    /// Лобби: открытые игры, ожидающие второго игрока.
    @GetMapping("/waiting")
    public List<GameShortResponse> waiting() {
        return gameService.waiting();
    }

    /// # POST `/api/games/{id}/join`
    /// Подключиться вторым игроком к ONLINE-игре.
    @PostMapping("/{id}/join")
    public GameStateResponse join(@PathVariable Long id,
                                  @AuthenticationPrincipal UserPrincipal principal) {
        return gameService.join(id, principal.id());
    }

    /// # GET `/api/games/{id}`
    /// Текущее состояние партии.
    @GetMapping("/{id}")
    public GameStateResponse get(@PathVariable Long id) {
        return gameService.get(id);
    }

    @GetMapping(value = "/{id}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> stream(@PathVariable Long id) {
        return ResponseEntity.ok()
                .header("Cache-Control", "no-store")
                .header("X-Accel-Buffering", "no")
                .body(gameSseService.subscribe(id, () -> gameService.get(id)));
    }

    /// # POST `/api/games/{id}/move`
    /// Ход: `{"x": 3, "y": 4}` и/или `{"boundary": [{"x":1,"y":1}, ...]}`.
    @PostMapping("/{id}/move")
    public GameStateResponse move(
        @PathVariable Long id,
        @Valid @RequestBody MoveRequest request,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return gameService.move(id, request, principal.id());
    }

    public record DifficultyRequest(@NotNull BotDifficulty difficulty) {}
    public record BotTurnRequest(@NotNull Long version) {}

    @PatchMapping("/{id}/bot/difficulty")
    public GameStateResponse setDifficulty(@PathVariable Long id,
            @Valid @RequestBody DifficultyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return gameService.setDifficulty(id, principal.id(), request.difficulty());
    }

    @PostMapping("/{id}/bot/turn")
    public BotTurnResponse botTurn(@PathVariable Long id,
            @Valid @RequestBody BotTurnRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return gameService.botTurn(id, principal.id(), request.version());
    }

    @PostMapping("/bot/demo/{position}")
    public BotDemoResponse demonstrate(@PathVariable String position) {
        return gameService.demonstrate(position);
    }

    @GetMapping("/{id}/replay")
    public GameReplayPage replay(@PathVariable Long id,
            @RequestParam(defaultValue = "0") @Min(0) int after,
            @AuthenticationPrincipal UserPrincipal principal) {
        return gameService.replay(id, principal.id(), after);
    }

    @PostMapping("/{id}/leave")
    public GameStateResponse leave(@PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return gameService.leave(id, principal.id());
    }

    /// # POST `/api/games/{id}/finish`
    /// LOCAL — завершить сразу. ONLINE — предложить/согласиться (повторное нажатие отменяет предложение).
    @PostMapping("/{id}/finish")
    public GameStateResponse finish(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal) {
        return gameService.finish(id, principal.id());
    }
}
