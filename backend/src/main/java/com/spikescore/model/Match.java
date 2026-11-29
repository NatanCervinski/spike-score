package com.spikescore.model;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "matches")
public class Match {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "team_a_name", nullable = false, length = 100)
    private String teamAName;

    @Column(name = "team_b_name", nullable = false, length = 100)
    private String teamBName;

    @Column(name = "match_format", nullable = false)
    private short matchFormat = 3;

    @Column(name = "pin_hash", nullable = false, length = 64)
    private String pinHash;

    @Column(name = "spectator_code", nullable = false, unique = true, length = 8)
    private String spectatorCode;

    @Column(nullable = false, length = 20)
    private String status = "CREATED";

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Column(name = "rules_snapshot", columnDefinition = "text")
    private String rulesSnapshot;

    protected Match() {}

    public Match(String teamAName, String teamBName, short matchFormat,
                 String pinHash, String spectatorCode) {
        this.teamAName = teamAName;
        this.teamBName = teamBName;
        this.matchFormat = matchFormat;
        this.pinHash = pinHash;
        this.spectatorCode = spectatorCode;
    }

    public Long getId() { return id; }

    public String getTeamAName() { return teamAName; }
    public void setTeamAName(String teamAName) { this.teamAName = teamAName; }

    public String getTeamBName() { return teamBName; }
    public void setTeamBName(String teamBName) { this.teamBName = teamBName; }

    public short getMatchFormat() { return matchFormat; }
    public void setMatchFormat(short matchFormat) { this.matchFormat = matchFormat; }

    public String getPinHash() { return pinHash; }
    public void setPinHash(String pinHash) { this.pinHash = pinHash; }

    public String getSpectatorCode() { return spectatorCode; }
    public void setSpectatorCode(String spectatorCode) { this.spectatorCode = spectatorCode; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getCreatedAt() { return createdAt; }

    public Instant getFinishedAt() { return finishedAt; }
    public void setFinishedAt(Instant finishedAt) { this.finishedAt = finishedAt; }

    public String getRulesSnapshot() { return rulesSnapshot; }
    public void setRulesSnapshot(String rulesSnapshot) { this.rulesSnapshot = rulesSnapshot; }
}
