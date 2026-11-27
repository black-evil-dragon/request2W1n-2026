package com.request2w1n.core.repositorues;

import com.request2w1n.core.models.RankedTicket;
import com.request2w1n.core.models.enums.RankedTicketStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RankedTicketRepository extends JpaRepository<RankedTicket, Long> {
    List<RankedTicket> findByStatusOrderByQueuePositionAsc(RankedTicketStatus status);
}
