package com.request2w1n.core.services;

import lombok.RequiredArgsConstructor;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RankedQueueScheduler {
    private final RankedQueueService queue;

    @Scheduled(fixedDelayString = "${app.ranked.tick-ms:500}")
    public void tick() {
        queue.tick();
    }
}
