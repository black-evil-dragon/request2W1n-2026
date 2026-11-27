package com.request2w1n.core.repositorues;

import com.request2w1n.core.models.RankedMatch;
import com.request2w1n.core.models.enums.RankedMatchStatus;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface RankedMatchRepository extends JpaRepository<RankedMatch, UUID> {
    List<RankedMatch> findByStatus(RankedMatchStatus status);

    @Query(
            "select m from RankedMatch m where m.status ="
                + " com.request2w1n.core.models.enums.RankedMatchStatus.FINISHED and"
                + " (m.firstPlayerId = :userId or m.secondPlayerId = :userId) order by m.finishedAt"
                + " desc, m.id desc")
    List<RankedMatch> findHistory(Long userId, Pageable pageable);
}
