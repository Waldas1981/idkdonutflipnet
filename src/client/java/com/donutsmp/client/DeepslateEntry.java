package com.donutsmp.client;

/** Debounces local terrain changes. No network or player movement. */
final class DeepslateEntry {
    static final int ENTER_TICKS = 16;
    static final int REARM_TICKS = 80;
    private int present;
    private int away;
    private boolean visited;

    boolean update(boolean supportedByDeepslate) {
        if (!supportedByDeepslate) {
            present = 0;
            if (visited && ++away >= REARM_TICKS) reset();
            return false;
        }
        away = 0;
        if (visited || ++present < ENTER_TICKS) return false;
        visited = true;
        return true;
    }

    void reset() {
        present = 0;
        away = 0;
        visited = false;
    }
}
