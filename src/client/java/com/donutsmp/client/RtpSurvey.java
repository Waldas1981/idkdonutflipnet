package com.donutsmp.client;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/** Client-only survey state. It has no network access or retry scheduler. */
final class RtpSurvey {
    static final int ARRIVAL_TICKS = 20 * 30;
    static final int SURVEY_TICKS = 20 * 60;
    private static final int MAX_CLUES = 64;
    private static final int CLUSTER_RADIUS = 8;

    enum Phase { READY, WAITING, LOOKING, FOUND, EMPTY, INCONCLUSIVE, TIMED_OUT }
    enum Kind { STORAGE, LIGHT, WORKSPACE }
    record Clue(Kind kind, int x, int y, int z, String name) {
        boolean within(Clue other) {
            long dx = (long) x - other.x, dy = (long) y - other.y, dz = (long) z - other.z;
            return dx * dx + dy * dy + dz * dz <= CLUSTER_RADIUS * CLUSTER_RADIUS;
        }
        String location() { return x + ", " + y + ", " + z; }
        boolean sameBlock(Clue other) { return x == other.x && y == other.y && z == other.z; }
    }

    private Phase phase = Phase.READY;
    private int remaining;
    private final List<Clue> clues = new ArrayList<>();
    private Clue strongest;
    private List<Clue> evidence = List.of();
    private final EnumSet<SurveyHeading> checked = EnumSet.noneOf(SurveyHeading.class);

    Phase phase() { return phase; }
    Clue strongest() { return strongest; }
    int seconds() { return (remaining + 19) / 20; }
    int count() { return clues.size(); }
    List<Clue> evidence() { return evidence; }
    boolean checked(SurveyHeading heading) { return checked.contains(heading); }
    int directions() { return checked.size(); }

    /** Suggest the nearest direction not yet viewed; ties favor turning right. */
    SurveyHeading nextHeading(SurveyHeading facing) {
        if (facing == null || !checked.contains(facing)) return facing;
        for (int turn = 1; turn <= 4; turn++) {
            SurveyHeading right = facing.clockwise(turn);
            if (!checked.contains(right)) return right;
            SurveyHeading left = facing.clockwise(8 - turn);
            if (!checked.contains(left)) return left;
        }
        return null;
    }

    void reset() { start(Phase.READY, 0); }

    boolean request() {
        if (phase == Phase.WAITING || phase == Phase.LOOKING) return false;
        start(Phase.WAITING, ARRIVAL_TICKS);
        return true;
    }

    void arrive() { start(Phase.LOOKING, SURVEY_TICKS); }

    private void start(Phase phase, int remaining) {
        this.phase = phase;
        this.remaining = remaining;
        this.clues.clear();
        this.strongest = null;
        this.evidence = List.of();
        this.checked.clear();
    }

    void tick(boolean surveyingWorld) {
        if (phase == Phase.WAITING) {
            if (--remaining <= 0) phase = Phase.TIMED_OUT;
        } else if (phase == Phase.LOOKING && surveyingWorld) {
            if (--remaining <= 0) phase = checked.size() == SurveyHeading.values().length && clues.isEmpty()
                    ? Phase.EMPTY : Phase.INCONCLUSIVE;
        }
    }

    void observe(SurveyHeading heading, List<Clue> visible) {
        if (phase != Phase.LOOKING) return;
        if (heading != null) checked.add(heading);
        for (Clue clue : visible) {
            if (clues.stream().anyMatch(clue::sameBlock)) continue;
            if (clues.size() == MAX_CLUES) clues.removeFirst();
            clues.add(clue);
        }
        strongest = clues.isEmpty() ? null : clues.getLast();
        evidence = strongest == null ? List.of() : List.of(strongest);
        int bestScore = 0;
        for (Clue center : clues) {
            if (center.kind() != Kind.STORAGE) continue;
            var kinds = EnumSet.noneOf(Kind.class);
            var support = new ArrayList<Clue>();
            support.add(center);
            kinds.add(center.kind());
            for (Clue item : clues) {
                if (center.within(item) && kinds.add(item.kind())) support.add(item);
            }
            if (support.size() > bestScore) {
                bestScore = support.size();
                strongest = center;
                evidence = List.copyOf(support);
            }
        }
        if (bestScore >= 2) {
            phase = Phase.FOUND;
            remaining = 0;
        }
    }
}
