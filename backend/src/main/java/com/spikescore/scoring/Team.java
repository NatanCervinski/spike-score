package com.spikescore.scoring;

public enum Team {
    A, B;

    public Team other() {
        return this == A ? B : A;
    }

    public static Team fromCode(String code) {
        return Team.valueOf(code);
    }
}
