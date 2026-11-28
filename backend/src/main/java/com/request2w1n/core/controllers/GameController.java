package com.request2w1n.core.controllers;

import com.request2w1n.core.dto.*;
import com.request2w1n.core.services.GameService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST-API игры «Точки».
 * <p>
 */
@RestController
@RequestMapping("/api/games")
@RequiredArgsConstructor
public class GameController {

    private final GameService gameService;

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
    public List<GameShortResponse> waiting(
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return gameService.waiting(principal.id());
    }

    @PostMapping("/matchmaking")
    public GameStateResponse matchmaking(
        @Valid @RequestBody CreateGameRequest request,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return gameService.matchmaking(request, principal.id());
    }

    /// # GET `/api/games/my`
    /// Показывает активные игры игрока
    @GetMapping("/my")
    public List<GameStateResponse> myGames(
        @AuthenticationPrincipal UserPrincipal principal) {
        return gameService.myActiveGames(principal.id());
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

    /// # POST `/api/games/{id}/move`
    /// Ход: `{"x": 3, "y": 4}` и/или `{"boundary": [{"x":1,"y":1}, ...]}`.
    @PostMapping("/{id}/move")
    public GameStateResponse move(
        @PathVariable Long id,
        @RequestBody MoveRequest request,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return gameService.move(id, request, principal.id());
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
