package com.donutsmp.client;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;

/** Runs without Minecraft or Fabric; pass an empty temporary directory. */
public final class PreferencesSmoke {
    public static void main(String[] args) throws Exception {
        Path file = Path.of(args[0], "config", "donutsmp.properties");
        Preferences config = new Preferences(file);
        check(config.enabled.isEmpty(), "initial modules are off");
        check(config.blur && config.hud && !config.amber && !config.wideScan && !config.autoDeepslate, "appearance defaults");
        check(!config.hasPreset(1), "no initial preset");
        config.toggle(Module.FPS);
        config.toggle(Module.RTP);
        config.savePreset(1);
        config.toggle(Module.FPS);
        config.toggle(Module.RTP);
        config.savePreset(2);
        config.toggle(Module.COORDS);
        config.amber = true;
        config.hud = false;
        config.wideScan = true;
        config.autoDeepslate = true;
        config.save();

        Preferences restored = new Preferences(file);
        check(restored.enabled.equals(EnumSet.of(Module.COORDS)), "saved module switches reload");
        check(restored.amber && !restored.hud && restored.wideScan && restored.autoDeepslate, "settings reload");
        check(restored.presetSize(1) == 2, "preset size");
        check(restored.hasPreset(2) && restored.presetSize(2) == 0, "empty preset remains a saved preset");
        restored.loadPreset(1);
        check(new Preferences(file).enabled.equals(EnumSet.of(Module.FPS, Module.RTP)), "preset load replaces active set");
        restored.loadPreset(2);
        check(restored.enabled.isEmpty(), "empty preset disables all");

        Files.writeString(file, "enabled=NOT_A_MODULE,HEALTH\npreset.1=NOT_A_MODULE,FPS\n");
        restored = new Preferences(file);
        check(restored.active(Module.HEALTH), "unknown ID does not discard valid toggles");
        check(restored.presetSize(1) == 1, "unknown ID does not discard valid preset entries");
        restored.hud = false;
        restored.enableExploration();
        var quick = new Preferences(file);
        check(quick.hud && quick.enabled.containsAll(EnumSet.of(Module.RTP, Module.VISIBLE_ESP, Module.TRAP,
                Module.COORDS, Module.WAYPOINT, Module.HEALTH)), "quick start restores HUD and retains other toggles");
        check(!quick.autoDeepslate && quick.presetSize(1) == 1, "quick start leaves automation and saved presets alone");
        check(Module.CHUNK_PLUS.matches("better finder") && !Module.CHUNK.matches("better finder"), "multiword search");
        try (var files = Files.list(file.getParent())) {
            check(files.count() == 1, "temporary files removed");
        }
        System.out.println("DonutSmp module search and preferences passed");
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }
}
