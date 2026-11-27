package com.request2w1n.bot.services;

import com.request2w1n.bot.dto.*;

import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.HashSet;

/** Оценка уже разрешённых движком ходов: захват, защита и развитие своих связей. */
@Service
public class BotStrategy {
    public BotDecision choose(BotChoiceRequest request) {
        var ids = new HashSet<String>();
        for (BotOption option : request.options()) {
            if (!ids.add(option.id()))
                throw new IllegalArgumentException("Идентификаторы ходов должны различаться");
        }
        String chosen;
        if ("offer".equals(request.situation())) {
            chosen = request.ownArea() >= request.enemyArea() ? "accept" : "decline";
            if (!ids.contains(chosen))
                throw new IllegalArgumentException("Нет подходящего ответа на предложение");
        } else {
            chosen =
                    request.options().stream()
                            .max(
                                    Comparator.comparingDouble(
                                                    (BotOption option) ->
                                                            score(option, request.seed()))
                                            .thenComparing(BotOption::id))
                            .orElseThrow(
                                    () ->
                                            new IllegalArgumentException(
                                                    "Не переданы разрешённые ходы"))
                            .id();
        }
        int thinkMs =
                550
                        + (int) Math.floorMod(request.seed() ^ chosen.hashCode(), 450)
                        + Math.min(50, request.options().size()) * 3;
        return new BotDecision(chosen, thinkMs);
    }

    private double score(BotOption option, long seed) {
        return option.gain() * 100
                + option.removed() * 150
                + option.threat() * 65
                + option.friendly() * 4
                + option.future() * 1.8
                - option.enemy() * 0.8
                + option.centrality() * 2
                - option.length() * 0.04
                + Math.floorMod(seed ^ option.id().hashCode(), 1000) / 20000.0;
    }
}
