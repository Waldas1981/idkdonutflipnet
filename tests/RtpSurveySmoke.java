package com.donutsmp.client;

import java.util.List;

public final class RtpSurveySmoke {
    public static void main(String[] args) {
        var survey = new RtpSurvey();
        check(survey.phase() == RtpSurvey.Phase.READY, "ready initially");
        check(survey.request() && !survey.request(), "block duplicate requests while waiting");
        for (int i = 0; i < RtpSurvey.ARRIVAL_TICKS; i++) survey.tick(true);
        check(survey.phase() == RtpSurvey.Phase.TIMED_OUT, "no teleport leaves a manual retry prompt");
        check(survey.request(), "new explicit request works after timeout");
        survey.arrive();
        check(!survey.request(), "do not interrupt a 60-second survey");
        int before = survey.seconds();
        for (int i = 0; i < 100; i++) survey.tick(false);
        check(survey.seconds() == before, "a menu does not use the exploration budget");
        var chest = new RtpSurvey.Clue(RtpSurvey.Kind.STORAGE, 10, 64, 10, "Chest");
        var distant = new RtpSurvey.Clue(RtpSurvey.Kind.LIGHT, 80, 64, 80, "Torch");
        var near = new RtpSurvey.Clue(RtpSurvey.Kind.WORKSPACE, 12, 64, 11, "Crafting table");
        survey.observe(List.of(chest, chest, distant));
        check(survey.count() == 2 && survey.phase() == RtpSurvey.Phase.LOOKING, "duplicates and unrelated blocks don't indicate a cluster");
        survey.observe(List.of(near));
        check(survey.phase() == RtpSurvey.Phase.FOUND && chest.equals(survey.strongest()), "nearby mixed clues stop the search at the storage block");
        survey.observe(List.of(distant));
        check(survey.count() == 3, "completed survey is stable");
        check(survey.request() && survey.count() == 0 && survey.strongest() == null, "new request clears the last location");
        survey.arrive();
        survey.observe(List.of());
        for (int i = 0; i < RtpSurvey.SURVEY_TICKS; i++) survey.tick(true);
        check(survey.phase() == RtpSurvey.Phase.EMPTY, "empty survey never queues another request");
        survey.arrive();
        survey.observe(List.of(distant));
        for (int i = 0; i < RtpSurvey.SURVEY_TICKS; i++) survey.tick(true);
        check(survey.phase() == RtpSurvey.Phase.INCONCLUSIVE, "one clue never proves a structure");
        survey.reset();
        check(survey.phase() == RtpSurvey.Phase.READY && survey.count() == 0, "world or module reset");
        System.out.println("DonutSmp RTP survey transitions passed");
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }
}
