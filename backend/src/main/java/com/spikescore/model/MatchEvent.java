package com.spikescore.model;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "match_events")
public class MatchEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "match_id", nullable = false)
    private Long matchId;

    @Column(name = "event_type", nullable = false, length = 30)
    private String eventType;

    @Column(length = 100)
    private String payload;

    @Column(name = "set_number", nullable = false)
    private short setNumber;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private boolean undone = false;

    protected MatchEvent() {}

    public MatchEvent(Long matchId, String eventType, String payload, short setNumber) {
        this.matchId = matchId;
        this.eventType = eventType;
        this.payload = payload;
        this.setNumber = setNumber;
    }

    public Long getId() { return id; }

    public Long getMatchId() { return matchId; }

    public String getEventType() { return eventType; }

    public String getPayload() { return payload; }

    public short getSetNumber() { return setNumber; }

    public Instant getCreatedAt() { return createdAt; }

    public boolean isUndone() { return undone; }
    public void setUndone(boolean undone) { this.undone = undone; }
}
