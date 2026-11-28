package com.request2w1n.core.services;

import com.request2w1n.core.dto.GameFilter;
import com.request2w1n.core.dto.GameHistoryPage;
import com.request2w1n.core.dto.GameStateResponse;
import com.request2w1n.core.models.Game;
import com.request2w1n.core.repositories.GameRepository;

import jakarta.persistence.criteria.Predicate;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class GameQueryService {
    private final GameRepository games;
    private final CurrentUserService currentUser;

    public GameHistoryPage history(Long userId, int page) {
        var history = games.findHistory(userId, PageRequest.of(page, 20));
        return new GameHistoryPage(history.getContent(), history.hasNext(), currentUser.getById(userId).getRating());
    }

    public List<GameStateResponse> list(GameFilter filter, int page, int limit) {
        Specification<Game> specification =
                (root, query, cb) -> {
                    List<Predicate> conditions = new ArrayList<>();
                    if (filter.status() != null)
                        conditions.add(cb.equal(root.get("status"), filter.status()));
                    if (filter.mode() != null)
                        conditions.add(cb.equal(root.get("mode"), filter.mode()));
                    if (filter.size() != null)
                        conditions.add(cb.equal(root.get("size"), filter.size()));
                    if (filter.playerId() != null)
                        conditions.add(
                                cb.or(
                                        cb.equal(
                                                root.get("blackPlayer").get("id"),
                                                filter.playerId()),
                                        cb.equal(
                                                root.get("redPlayer").get("id"),
                                                filter.playerId())));
                    return cb.and(conditions.toArray(Predicate[]::new));
                };
        return games.findAll(
                        specification,
                        PageRequest.of(
                                page,
                                limit,
                                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))))
                .map(GameStateResponse::from)
                .getContent();
    }
}
