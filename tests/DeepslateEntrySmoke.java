package com.donutsmp.client;

public final class DeepslateEntrySmoke {
    public static void main(String[] args) {
        var entry = new DeepslateEntry();
        check(!entry.update(true), "brief contact doesn't start a survey");
        check(!entry.update(false), "leaving interrupts the initial debounce");
        for (int i = 1; i < DeepslateEntry.ENTER_TICKS; i++) check(!entry.update(true), "wait for stable footing");
        check(entry.update(true), "one start on stable entry");
        for (int i = 0; i < 1500; i++) check(!entry.update(true), "no repeat while standing still");
        for (int i = 1; i < DeepslateEntry.REARM_TICKS; i++) check(!entry.update(false), "short absence stays disarmed");
        check(!entry.update(true), "hopping back in doesn't start another survey");
        for (int i = 0; i < DeepslateEntry.REARM_TICKS; i++) check(!entry.update(false), "rearm without starting");
        for (int i = 1; i < DeepslateEntry.ENTER_TICKS; i++) check(!entry.update(true), "debounce the next visit too");
        check(entry.update(true), "can survey on a new visit");
        entry.reset();
        for (int i = 1; i < DeepslateEntry.ENTER_TICKS; i++) check(!entry.update(true), "reset starts fresh");
        check(entry.update(true), "enter in a new world");
        System.out.println("DonutSmp deepslate entry trigger passed");
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }
}
