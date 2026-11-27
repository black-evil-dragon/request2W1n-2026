package com.request2w1n.core.services;

import com.request2w1n.core.dto.RankedStateDto;
import com.request2w1n.core.exception.ApiException;
import com.request2w1n.core.game.RankedGameGateway;
import com.request2w1n.core.game.RankedGameStart;
import com.request2w1n.core.models.*;
import com.request2w1n.core.models.enums.*;
import com.request2w1n.core.repositorues.*;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/** Очередь и подтверждения хранятся в БД; общая блокировка защищает от двойного подбора. */
@Service
@Transactional
@RequiredArgsConstructor
public class RankedQueueService {
    private final RankedQueueLockRepository locks;
    private final RankedTicketRepository tickets;
    private final RankedMatchRepository matches;
    private final PlayerRatingService ratings;
    private final ObjectProvider<RankedGameGateway> gateways;
    private final Clock clock;

    public RankedStateDto state(Long userId) {
        RankedQueueLock lock = locks.acquire();
        if (gateways.getIfAvailable() != null) advance(lock);
        RankedTicket ticket = tickets.findById(userId).orElse(null);
        if (ticket != null && ticket.getStatus() == RankedTicketStatus.SEARCHING)
            ticket.setSeenAt(clock.instant());
        return view(ticket, lock);
    }

    public RankedStateDto search(Long userId) {
        RankedGameGateway game = gateway();
        RankedQueueLock lock = locks.acquire();
        advance(lock);
        RankedTicket ticket =
                tickets.findById(userId).orElseGet(() -> tickets.save(new RankedTicket(userId)));
        if (blocked(ticket)) throw conflict("Поиск временно заблокирован");
        if (ticket.getStatus() == RankedTicketStatus.IDLE) {
            UUID room = UUID.randomUUID();
            game.reserve(room, userId);
            ticket.setRoomId(room);
            ticket.setMatchId(null);
            ticket.setStatus(RankedTicketStatus.SEARCHING);
            ticket.setQueuePosition(lock.append());
            ticket.setQueuedAt(clock.instant());
            ticket.setNotice(null);
        }
        ticket.setSeenAt(clock.instant());
        pair();
        return view(ticket, lock);
    }

    public RankedStateDto cancel(Long userId) {
        RankedQueueLock lock = locks.acquire();
        if (gateways.getIfAvailable() != null) advance(lock);
        RankedTicket ticket = tickets.findById(userId).orElse(null);
        if (ticket != null && ticket.getStatus() == RankedTicketStatus.FOUND) {
            throw conflict("Отклоните найденный матч в окне подтверждения");
        }
        if (ticket != null && ticket.getStatus() == RankedTicketStatus.SEARCHING) {
            gateway().discard(ticket.getRoomId());
            idle(ticket);
        }
        return view(ticket, lock);
    }

    public RankedStateDto respond(Long userId, UUID matchId, boolean accept) {
        RankedQueueLock lock = locks.acquire();
        advance(lock);
        RankedMatch match =
                matches.findById(matchId)
                        .orElseThrow(() -> conflict("Предложение матча уже изменилось"));
        if (!match.contains(userId)) throw ApiException.forbidden("Это не ваш матч");
        if (match.getStatus() == RankedMatchStatus.ACTIVE && accept)
            return view(tickets.findById(userId).orElseThrow(), lock);
        if (match.getStatus() != RankedMatchStatus.AWAITING_ACCEPTANCE)
            throw conflict("Предложение матча уже изменилось");
        if (!accept) {
            decline(match, userId, lock, clock.instant());
        } else {
            if (match.getFirstPlayerId().equals(userId)) match.setFirstAccepted(true);
            else match.setSecondAccepted(true);
            if (match.isFirstAccepted() && match.isSecondAccepted()) start(match);
        }
        pair();
        return view(tickets.findById(userId).orElseThrow(), lock);
    }

    public void tick() {
        if (gateways.getIfAvailable() == null) return;
        advance(locks.acquire());
    }

    private void advance(RankedQueueLock lock) {
        Instant now = clock.instant();
        for (RankedMatch match : matches.findByStatus(RankedMatchStatus.AWAITING_ACCEPTANCE)) {
            if (match.getDeadline().isAfter(now)) continue;
            // Блокировка отсчитывается от дедлайна, поэтому перезапуск не продлевает её.
            if (match.isFirstAccepted() != match.isSecondAccepted()) {
                decline(
                        match,
                        match.isFirstAccepted()
                                ? match.getSecondPlayerId()
                                : match.getFirstPlayerId(),
                        lock,
                        match.getDeadline());
            } else {
                penalize(
                        tickets.findById(match.getFirstPlayerId()).orElseThrow(),
                        match.getDeadline());
                penalize(
                        tickets.findById(match.getSecondPlayerId()).orElseThrow(),
                        match.getDeadline());
                match.setStatus(RankedMatchStatus.CANCELLED);
            }
        }
        for (RankedTicket ticket :
                tickets.findByStatusOrderByQueuePositionAsc(RankedTicketStatus.SEARCHING)) {
            if (!ticket.getSeenAt().plusSeconds(30).isAfter(now)) {
                gateway().discard(ticket.getRoomId());
                idle(ticket);
            }
        }
        pair();
    }

    private void pair() {
        var queue = tickets.findByStatusOrderByQueuePositionAsc(RankedTicketStatus.SEARCHING);
        for (int i = 0; i + 1 < queue.size(); i += 2) {
            RankedTicket first = queue.get(i), second = queue.get(i + 1);
            RankedMatch match = new RankedMatch();
            match.setId(UUID.randomUUID());
            match.setRoomId(first.getRoomId());
            match.setFirstPlayerId(first.getUserId());
            match.setSecondPlayerId(second.getUserId());
            match.setStatus(RankedMatchStatus.AWAITING_ACCEPTANCE);
            match.setCreatedAt(clock.instant());
            match.setDeadline(clock.instant().plusSeconds(20));
            matches.save(match);
            for (RankedTicket ticket : new RankedTicket[] {first, second}) {
                ticket.setStatus(RankedTicketStatus.FOUND);
                ticket.setMatchId(match.getId());
            }
        }
    }

    private void start(RankedMatch match) {
        // Один порядок блокировок пользователей во всех парных операциях.
        Long firstId = match.getFirstPlayerId(), secondId = match.getSecondPlayerId();
        ratings.internal(Math.min(firstId, secondId));
        ratings.internal(Math.max(firstId, secondId));
        match.setFirstRating(ratings.internal(firstId).getRating());
        match.setSecondRating(ratings.internal(secondId).getRating());
        gateway()
                .start(
                        new RankedGameStart(
                                match.getId(),
                                match.getRoomId(),
                                firstId,
                                secondId,
                                match.getFirstRating(),
                                match.getSecondRating(),
                                10,
                                5));
        match.setStatus(RankedMatchStatus.ACTIVE);
        for (Long id : new Long[] {firstId, secondId})
            tickets.findById(id).orElseThrow().setStatus(RankedTicketStatus.ACTIVE);
        RankedTicket second = tickets.findById(secondId).orElseThrow();
        gateway().discard(second.getRoomId());
        second.setRoomId(match.getRoomId());
    }

    private void decline(RankedMatch match, Long declinedId, RankedQueueLock lock, Instant at) {
        Long otherId =
                match.getFirstPlayerId().equals(declinedId)
                        ? match.getSecondPlayerId()
                        : match.getFirstPlayerId();
        penalize(tickets.findById(declinedId).orElseThrow(), at);
        RankedTicket other = tickets.findById(otherId).orElseThrow();
        gateway().discard(other.getRoomId());
        UUID room = UUID.randomUUID();
        gateway().reserve(room, otherId);
        other.setRoomId(room);
        other.setMatchId(null);
        other.setStatus(RankedTicketStatus.SEARCHING);
        other.setQueuePosition(lock.prepend());
        other.setSeenAt(clock.instant());
        other.setNotice("Соперник отклонил матч. Вы возвращены в начало очереди.");
        match.setStatus(RankedMatchStatus.CANCELLED);
    }

    private void penalize(RankedTicket ticket, Instant at) {
        gateway().discard(ticket.getRoomId());
        idle(ticket);
        ticket.setBlockedUntil(at.plusSeconds(30));
        ticket.setNotice("Матч не принят. Поиск заблокирован на 30 секунд.");
    }

    private void idle(RankedTicket ticket) {
        ticket.setStatus(RankedTicketStatus.IDLE);
        ticket.setRoomId(null);
        ticket.setMatchId(null);
    }

    private boolean blocked(RankedTicket ticket) {
        return ticket.getBlockedUntil() != null
                && ticket.getBlockedUntil().isAfter(clock.instant());
    }

    private RankedStateDto view(RankedTicket ticket, RankedQueueLock lock) {
        String status =
                ticket == null ? "IDLE" : blocked(ticket) ? "COOLDOWN" : ticket.getStatus().name();
        RankedMatch match =
                ticket != null && ticket.getMatchId() != null
                        ? matches.findById(ticket.getMatchId()).orElseThrow()
                        : null;
        boolean first = match != null && match.getFirstPlayerId().equals(ticket.getUserId());
        Integer position =
                "SEARCHING".equals(status)
                        ? tickets.findByStatusOrderByQueuePositionAsc(RankedTicketStatus.SEARCHING)
                                        .indexOf(ticket)
                                + 1
                        : null;
        return new RankedStateDto(
                status,
                gateways.getIfAvailable() != null,
                lock.nextRevision(),
                clock.instant(),
                ticket == null ? null : ticket.getNotice(),
                ticket == null ? null : ticket.getQueuedAt(),
                position,
                match == null ? null : match.getId(),
                match == null ? null : first ? match.getSecondPlayerId() : match.getFirstPlayerId(),
                match != null && (first ? match.isFirstAccepted() : match.isSecondAccepted()),
                match != null && (first ? match.isSecondAccepted() : match.isFirstAccepted()),
                match == null ? null : match.getDeadline(),
                ticket == null ? null : ticket.getBlockedUntil(),
                "ACTIVE".equals(status) ? match.getRoomId() : null);
    }

    private RankedGameGateway gateway() {
        RankedGameGateway game = gateways.getIfAvailable();
        if (game == null)
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "GAME_MODULE_UNAVAILABLE",
                    "Игровой модуль ещё не подключён");
        return game;
    }

    private ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, "RANKED_STATE_CHANGED", message);
    }
}
