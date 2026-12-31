package com.donutsmp.client;

/** World compass directions, ordered clockwise from Minecraft north (-Z). */
enum SurveyHeading {
    N, NE, E, SE, S, SW, W, NW;

    private static final SurveyHeading[] HEADINGS = values();

    static SurveyHeading fromVector(double dx, double dz) {
        int sector = (int) Math.round(Math.atan2(dx, -dz) / (Math.PI / 4));
        return HEADINGS[Math.floorMod(sector, HEADINGS.length)];
    }

    SurveyHeading clockwise(int steps) { return HEADINGS[(ordinal() + steps) % HEADINGS.length]; }
}
