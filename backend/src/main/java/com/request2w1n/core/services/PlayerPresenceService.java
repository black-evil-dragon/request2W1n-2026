package com.request2w1n.core.services;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class PlayerPresenceService {
    private static final long ONLINE_SECONDS = 60;
    private final ConcurrentHashMap<Long, Instant> onlineUntil = new ConcurrentHashMap<>();

    public long heartbeat(Long userId) {
        Instant now = Instant.now();
        onlineUntil.merge(userId, now.plusSeconds(ONLINE_SECONDS),
                (previous, next) -> previous.isAfter(next) ? previous : next);
        return onlineUntil.values().stream().filter(expiry -> expiry.isAfter(now)).count();
    }

    @Scheduled(fixedDelay = 60000)
    void clearExpired() {
        Instant now = Instant.now();
        onlineUntil.entrySet().removeIf(entry -> !entry.getValue().isAfter(now));
    }
}
