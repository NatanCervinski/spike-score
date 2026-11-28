package com.spikescore.repository;

import com.spikescore.model.MatchState;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MatchStateRepository extends JpaRepository<MatchState, Long> {
}
