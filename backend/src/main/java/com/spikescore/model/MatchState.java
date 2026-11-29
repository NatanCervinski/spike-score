package com.spikescore.model;

import jakarta.persistence.*;

@Entity
@Table(name = "match_states")
public class MatchState {

    @Id
    @Column(name = "match_id")
    private Long matchId;

    @Column(name = "current_set", nullable = false)
    private short currentSet = 1;

    @Column(name = "score_a", nullable = false)
    private short scoreA;

    @Column(name = "score_b", nullable = false)
    private short scoreB;

    @Column(name = "sets_won_a", nullable = false)
    private short setsWonA;

    @Column(name = "sets_won_b", nullable = false)
    private short setsWonB;

    @Column(name = "timeouts_a", nullable = false)
    private short timeoutsA;

    @Column(name = "timeouts_b", nullable = false)
    private short timeoutsB;

    @Column(name = "serving_team", length = 1)
    private String servingTeam;

    @Column(name = "sides_swapped", nullable = false)
    private boolean sidesSwapped = false;

    @Column(name = "set_scores", nullable = false, columnDefinition = "text")
    private String setScores = "[]";

    protected MatchState() {}

    public MatchState(Long matchId) {
        this.matchId = matchId;
    }

    public Long getMatchId() { return matchId; }

    public short getCurrentSet() { return currentSet; }
    public void setCurrentSet(short currentSet) { this.currentSet = currentSet; }

    public short getScoreA() { return scoreA; }
    public void setScoreA(short scoreA) { this.scoreA = scoreA; }

    public short getScoreB() { return scoreB; }
    public void setScoreB(short scoreB) { this.scoreB = scoreB; }

    public short getSetsWonA() { return setsWonA; }
    public void setSetsWonA(short setsWonA) { this.setsWonA = setsWonA; }

    public short getSetsWonB() { return setsWonB; }
    public void setSetsWonB(short setsWonB) { this.setsWonB = setsWonB; }

    public short getTimeoutsA() { return timeoutsA; }
    public void setTimeoutsA(short timeoutsA) { this.timeoutsA = timeoutsA; }

    public short getTimeoutsB() { return timeoutsB; }
    public void setTimeoutsB(short timeoutsB) { this.timeoutsB = timeoutsB; }

    public String getServingTeam() { return servingTeam; }
    public void setServingTeam(String servingTeam) { this.servingTeam = servingTeam; }

    public boolean isSidesSwapped() { return sidesSwapped; }
    public void setSidesSwapped(boolean sidesSwapped) { this.sidesSwapped = sidesSwapped; }

    public String getSetScores() { return setScores; }
    public void setSetScores(String setScores) { this.setScores = setScores; }
}
