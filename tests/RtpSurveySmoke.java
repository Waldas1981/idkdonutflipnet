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
        survey.observe(SurveyHeading.N, List.of(chest, chest, distant));
        check(survey.count() == 2 && survey.phase() == RtpSurvey.Phase.LOOKING, "duplicates and unrelated blocks don't indicate a cluster");
        check(survey.directions() == 1 && survey.checked(SurveyHeading.N), "record sampled direction once");
        check(survey.nextHeading(SurveyHeading.N) == SurveyHeading.NE, "recommend closest unviewed heading");
        check(SurveyHeading.fromVector(1, 0) == SurveyHeading.E && SurveyHeading.fromVector(0, 1) == SurveyHeading.S, "Minecraft compass signs");
        survey.observe(SurveyHeading.N, List.of(near));
        check(survey.phase() == RtpSurvey.Phase.FOUND && chest.equals(survey.strongest()), "nearby mixed clues stop the search at the storage block");
        survey.observe(SurveyHeading.N, List.of(distant));
        check(survey.evidence().equals(List.of(chest, near)), "keep the evidence beside the lead");
        check(survey.count() == 3, "completed survey is stable");
        check(survey.request() && survey.count() == 0 && survey.strongest() == null, "new request clears the last location");
        survey.arrive();
        for (var sector : SurveyHeading.values()) survey.observe(sector, List.of());
        check(survey.nextHeading(SurveyHeading.N) == null && survey.directions() == 8, "no suggestion once all directions were viewed");
        for (int i = 0; i < RtpSurvey.SURVEY_TICKS; i++) survey.tick(true);
        check(survey.phase() == RtpSurvey.Phase.EMPTY, "empty survey never queues another request");
        survey.arrive();
        survey.observe(SurveyHeading.N, List.of(distant));
        for (int i = 0; i < RtpSurvey.SURVEY_TICKS; i++) survey.tick(true);
        check(survey.phase() == RtpSurvey.Phase.INCONCLUSIVE, "one clue never proves a structure");
        survey.arrive();
        survey.observe(null, List.of());
        for (int i = 0; i < RtpSurvey.SURVEY_TICKS; i++) survey.tick(true);
        check(survey.phase() == RtpSurvey.Phase.INCONCLUSIVE && survey.directions() == 0, "unviewed area is never reported empty");
        survey.reset();
        check(survey.phase() == RtpSurvey.Phase.READY && survey.count() == 0, "world or module reset");
        System.out.println("DonutSmp RTP survey transitions passed");
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }
}
