package com.spikescore.repository;

import com.spikescore.model.MatchState;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface MatchStateRepository extends JpaRepository<MatchState, Long> {

    /**
     * Trava a linha de estado pelo restante da transação, serializando
     * mutações concorrentes da mesma partida (pontuação, undo).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM MatchState s WHERE s.matchId = :matchId")
    Optional<MatchState> lockByMatchId(@Param("matchId") Long matchId);
}
