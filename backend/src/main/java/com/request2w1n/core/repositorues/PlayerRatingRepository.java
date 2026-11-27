package com.request2w1n.core.repositorues;

import com.request2w1n.core.models.PlayerRating;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PlayerRatingRepository extends JpaRepository<PlayerRating, Long> {}
