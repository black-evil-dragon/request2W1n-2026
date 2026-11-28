package com.request2w1n.core.services;

import com.request2w1n.core.dto.GameStateResponse;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class GameSseService {

    private static final long EMITTER_TIMEOUT_MS = 5 * 60 * 1000L; // 5 минут

    private final Map<Long, List<SseEmitter>> rooms = new ConcurrentHashMap<>();

    public SseEmitter subscribe(Long gameId, GameStateResponse initialState) {
        SseEmitter emitter = new SseEmitter(EMITTER_TIMEOUT_MS);
        List<SseEmitter> list = rooms.computeIfAbsent(gameId, k -> new CopyOnWriteArrayList<>());
        list.add(emitter);

        Runnable cleanup = () -> remove(gameId, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(e -> cleanup.run());

        try {
            emitter.send(SseEmitter.event().name("game-state").data(initialState));
        } catch (IOException e) {
            cleanup.run();
        }

        return emitter;
    }

    /**
     * Отправляет состояние всем подписчикам комнаты строго после коммита текущей транзакции БД.
     */
    public void broadcastAfterCommit(Long gameId, GameStateResponse state) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sendToAll(gameId, state);
                }
            });
        } else {
            sendToAll(gameId, state);
        }
    }

    /**
     * Heartbeat раз в 15 секунд, чтобы прокси/браузер не закрывали соединение по таймауту неактивности.
     */
    @Scheduled(fixedRate = 15000)
    public void ping() {
        rooms.forEach((gameId, list) -> {
            for (SseEmitter emitter : list) {
                try {
                    emitter.send(SseEmitter.event().comment("ping"));
                } catch (IOException e) {
                    remove(gameId, emitter);
                }
            }
        });
    }

    private void sendToAll(Long gameId, GameStateResponse state) {
        List<SseEmitter> list = rooms.get(gameId);
        if (list == null) {
            return;
        }
        for (SseEmitter emitter : list) {
            try {
                emitter.send(SseEmitter.event().name("game-state").data(state));
            } catch (IOException e) {
                remove(gameId, emitter);
            }
        }
    }

    private void remove(Long gameId, SseEmitter emitter) {
        List<SseEmitter> list = rooms.get(gameId);
        if (list != null) {
            list.remove(emitter);
            if (list.isEmpty()) {
                rooms.remove(gameId, list);
            }
        }
    }
}
