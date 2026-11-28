package com.request2w1n.core.controllers;

import com.request2w1n.core.dto.*;
import com.request2w1n.core.exception.ApiException;
import com.request2w1n.core.services.GameQueryService;
import com.request2w1n.core.services.GameService;
import com.request2w1n.core.services.GameSseService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * REST-API игры «Точки».
 */
@RestController
@RequestMapping("/api/games")
@RequiredArgsConstructor
@Validated
public class GameController {

    private final GameService gameService;
    private final GameQueryService gameQueryService;
    private final GameSseService sseService;

    /// # GET `/api/games?status=WAITING&mode=ONLINE&size=10&mine=true&page=0&limit=50`
    @GetMapping
    public List<GameStateResponse> list(
        @Valid @ModelAttribute GameFilter filter,
        @RequestParam(defaultValue = "false") boolean mine,
        @RequestParam(defaultValue = "0") @Min(0) @Max(1000000) int page,
        @RequestParam(defaultValue = "50") @Min(1) @Max(100) int limit,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        if (mine && filter.playerId() != null && !filter.playerId().equals(principal.id())) {
            throw ApiException.badRequest("mine и playerId указывают разных игроков");
        }
        GameFilter effectiveFilter = mine
            ? new GameFilter(filter.status(), filter.mode(), filter.size(), principal.id())
            : filter;
        return gameQueryService.list(effectiveFilter, page, limit);
    }

    @GetMapping(value = "/{id}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@PathVariable Long id) {
        return sseService.subscribe(id, gameService.get(id));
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
    /// Лобби: открытые игры, ожидающие второго игрока (сортировка по близости рейтинга).
    @GetMapping("/waiting")
    public List<GameShortResponse> waiting(
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return gameService.waiting(principal.id());
    }

    /// # POST `/api/games/matchmaking`
    /// Автоподбор соперника по рейтингу или создание новой ONLINE-игры.
    @PostMapping("/matchmaking")
    public GameStateResponse matchmaking(
        @Valid @RequestBody CreateGameRequest request,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return gameService.matchmaking(request, principal.id());
    }

    /// # GET `/api/games/my`
    /// Показывает активные игры игрока.
    @GetMapping("/my")
    public List<GameStateResponse> myGames(
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return gameService.myActiveGames(principal.id());
    }

    /// # POST `/api/games/{id}/join`
    /// Подключиться вторым игроком к ONLINE-игре.
    @PostMapping("/{id}/join")
    public GameStateResponse join(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return gameService.join(id, principal.id());
    }

    /// # GET `/api/games/{id}`
    /// Текущее состояние партии.
    @GetMapping("/{id}")
    public GameStateResponse get(@PathVariable Long id) {
        return gameService.get(id);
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

    /// # POST `/api/games/{id}/finish`
    /// LOCAL — завершить сразу. ONLINE — предложить/согласиться (повторное нажатие отменяет предложение).
    @PostMapping("/{id}/finish")
    public GameStateResponse finish(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return gameService.finish(id, principal.id());
    }
}
