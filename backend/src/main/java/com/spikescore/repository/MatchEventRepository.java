package com.spikescore.repository;

import com.spikescore.model.MatchEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MatchEventRepository extends JpaRepository<MatchEvent, Long> {

    List<MatchEvent> findByMatchIdOrderByCreatedAtAscIdAsc(Long matchId);

    List<MatchEvent> findByMatchIdAndUndoneOrderByCreatedAtDescIdDesc(Long matchId, boolean undone);
}
