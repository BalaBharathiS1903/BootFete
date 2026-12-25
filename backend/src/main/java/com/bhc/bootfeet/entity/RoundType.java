package com.bhc.bootfeet.entity;

public enum RoundType {
    PRELIMS,
    FINALS,
    PRELIMS_MAINS;

    public String label() {
        return switch (this) {
            case PRELIMS -> "Prelims";
            case FINALS -> "Mains";
            case PRELIMS_MAINS -> "Prelims & Mains";
        };
    }

    public java.util.List<RoundType> scoringRounds() {
        return this == PRELIMS_MAINS ? java.util.List.of(PRELIMS, FINALS) : java.util.List.of(this);
    }
}
