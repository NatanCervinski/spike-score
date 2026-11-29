package com.spikescore.repository;

import com.spikescore.model.Match;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MatchRepository extends JpaRepository<Match, Long> {

    Optional<Match> findBySpectatorCode(String spectatorCode);

    boolean existsBySpectatorCode(String spectatorCode);

    List<Match> findByStatusInOrderByCreatedAtDesc(Collection<String> statuses);
}
