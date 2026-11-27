package com.request2w1n.core.repositorues;

import com.request2w1n.core.models.RankedQueueLock;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.*;
import org.springframework.stereotype.Repository;

@Repository
public interface RankedQueueLockRepository extends JpaRepository<RankedQueueLock, Integer> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from RankedQueueLock q where q.id = 1")
    RankedQueueLock acquire();
}
