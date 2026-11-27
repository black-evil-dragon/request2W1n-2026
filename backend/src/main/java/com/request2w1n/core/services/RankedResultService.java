package com.request2w1n.core.services;

import com.request2w1n.core.exception.ApiException;
import com.request2w1n.core.game.RankedGameResult;
import com.request2w1n.core.game.RankedGameResult.FinishReason;
import com.request2w1n.core.models.*;
import com.request2w1n.core.models.enums.*;
import com.request2w1n.core.repositorues.*;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Objects;

/** Вызывается серверным движком в той же транзакции, что сохраняет итог партии. */
@Service
@Transactional
@RequiredArgsConstructor
public class RankedResultService {
    private final RankedQueueLockRepository locks;
    private final RankedMatchRepository matches;
    private final RankedTicketRepository tickets;
    private final PlayerRatingService ratings;
    private final Clock clock;

    public boolean complete(RankedGameResult result) {
        if (result == null || result.matchId() == null)
            throw ApiException.badRequest("Не указан рейтинговый матч");
        locks.acquire();
        RankedMatch match =
                matches.findById(result.matchId())
                        .orElseThrow(() -> ApiException.notFound("Рейтинговый матч не найден"));
        validate(match, result);
        if (match.getStatus() == RankedMatchStatus.FINISHED) {
            if (!sameResult(match, result))
                throw ApiException.badRequest("Итог матча уже сохранён с другими данными");
            return false;
        }
        if (match.getStatus() != RankedMatchStatus.ACTIVE)
            throw ApiException.badRequest("Матч ещё не начался");
        Long firstId = match.getFirstPlayerId(), secondId = match.getSecondPlayerId();
        ratings.internal(Math.min(firstId, secondId));
        ratings.internal(Math.max(firstId, secondId));
        int delta = 0;
        if (firstId.equals(result.winnerId())) {
            delta =
                    RatingFormula.winnerGain(
                            match.getFirstRating(),
                            match.getSecondRating(),
                            result.firstArea(),
                            result.secondArea());
        } else if (secondId.equals(result.winnerId())) {
            delta =
                    -RatingFormula.winnerGain(
                            match.getSecondRating(),
                            match.getFirstRating(),
                            result.secondArea(),
                            result.firstArea());
        }
        ratings.internal(firstId).record(delta);
        ratings.internal(secondId).record(-delta);
        match.setWinnerId(result.winnerId());
        match.setAbandonedBy(result.abandonedBy());
        match.setFirstArea(result.firstArea());
        match.setSecondArea(result.secondArea());
        match.setFirstDelta(delta);
        match.setSecondDelta(-delta);
        match.setFinishReason(result.reason());
        match.setFinishedAt(clock.instant());
        match.setStatus(RankedMatchStatus.FINISHED);
        for (Long id : new Long[] {firstId, secondId}) {
            RankedTicket ticket = tickets.findById(id).orElseThrow();
            ticket.setStatus(RankedTicketStatus.IDLE);
            ticket.setMatchId(null);
            ticket.setRoomId(null);
            ticket.setNotice(null);
        }
        return true;
    }

    private void validate(RankedMatch match, RankedGameResult result) {
        if (result.reason() == null
                || !Double.isFinite(result.firstArea())
                || !Double.isFinite(result.secondArea())
                || result.firstArea() < 0
                || result.secondArea() < 0
                || result.firstArea() + result.secondArea() > 100) {
            throw ApiException.badRequest("Некорректный итог матча");
        }
        if (result.reason() == FinishReason.DRAW) {
            if (result.winnerId() != null || result.firstArea() != result.secondArea())
                throw ApiException.badRequest("Некорректная ничья");
        } else if (result.winnerId() == null || !match.contains(result.winnerId())) {
            throw ApiException.badRequest("Победитель должен участвовать в матче");
        }
        if (result.reason() == FinishReason.ABANDONED) {
            if (result.abandonedBy() == null
                    || !match.contains(result.abandonedBy())
                    || result.abandonedBy().equals(result.winnerId())) {
                throw ApiException.badRequest("Покинувший матч игрок получает поражение");
            }
        } else if (result.abandonedBy() != null)
            throw ApiException.badRequest("Некорректная причина выхода");
        if (result.reason() == FinishReason.TERRITORY) {
            boolean firstWins = match.getFirstPlayerId().equals(result.winnerId());
            if (firstWins
                    ? result.firstArea() <= result.secondArea()
                    : result.secondArea() <= result.firstArea()) {
                throw ApiException.badRequest(
                        "Победитель по территории должен иметь большую площадь");
            }
        }
    }

    private boolean sameResult(RankedMatch match, RankedGameResult result) {
        return Objects.equals(match.getWinnerId(), result.winnerId())
                && Objects.equals(match.getAbandonedBy(), result.abandonedBy())
                && match.getFirstArea() == result.firstArea()
                && match.getSecondArea() == result.secondArea()
                && match.getFinishReason() == result.reason();
    }
}
