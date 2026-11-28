package com.request2w1n.core.services;

import com.request2w1n.core.dto.GameStateResponse;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

@Service
public class GameSseService {
    private final ConcurrentHashMap<Long, Set<Subscriber>> rooms = new ConcurrentHashMap<>();

    public SseEmitter subscribe(Long gameId, Supplier<GameStateResponse> loadState) {
        var subscriber = new Subscriber();
        var emitter = subscriber.emitter;
        Runnable cleanup = () -> remove(gameId, subscriber);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(error -> cleanup.run());
        rooms.compute(gameId, (id, room) -> {
            if (room == null) room = ConcurrentHashMap.newKeySet();
            room.add(subscriber);
            return room;
        });
        try {
            // Register first so a commit during the initial read cannot be missed.
            subscriber.send(loadState.get(), cleanup);
            return emitter;
        } catch (RuntimeException error) {
            cleanup.run();
            throw error;
        }
    }

    public void broadcastAfterCommit(GameStateResponse state) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                var room = rooms.get(state.id());
                if (room != null) {
                    room.forEach(subscriber -> subscriber.send(state, () -> remove(state.id(), subscriber)));
                }
            }
        });
    }

    @Scheduled(fixedRate = 15000)
    public void ping() {
        rooms.forEach((id, room) -> room.forEach(subscriber ->
                subscriber.write(SseEmitter.event().comment("ping"), () -> remove(id, subscriber))));
    }

    private void remove(Long id, Subscriber subscriber) {
        rooms.computeIfPresent(id, (key, room) -> {
            room.remove(subscriber);
            return room.isEmpty() ? null : room;
        });
    }

    private static final class Subscriber {
        private final SseEmitter emitter = new SseEmitter(300_000L);
        private long version = -1;

        synchronized void send(GameStateResponse state, Runnable cleanup) {
            if (state.version() <= version) return;
            version = state.version();
            write(SseEmitter.event().name("game-state").id(Long.toString(version)).data(state), cleanup);
        }

        void write(SseEmitter.SseEventBuilder event, Runnable cleanup) {
            try {
                emitter.send(event);
            } catch (IOException | IllegalStateException error) {
                cleanup.run();
            }
        }
    }
}
