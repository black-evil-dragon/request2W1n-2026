package com.request2w1n.bot.services;

import com.request2w1n.bot.dto.*;

import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Random;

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
        } else if ("EASY".equals(request.difficulty())) {
            chosen = request.options().get(new Random(request.seed()).nextInt(request.options().size())).id();
        } else {
            chosen =
                    request.options().stream()
                            .max(
                                    Comparator.comparingDouble(
                                                    (BotOption option) ->
                                                            score(option, request.difficulty()))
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

    private double score(BotOption option, String difficulty) {
        double territory = option.gain() * 100 + option.removed() * 150;
        double development = option.friendly() * 4 + option.centrality() * 2;
        if ("MEDIUM".equals(difficulty)) {
            return territory + development;
        }
        return territory + development + option.threat() * 90 + option.future() * 1.8
                - option.enemy() * 0.8 - option.length() * 0.04;
    }
}
