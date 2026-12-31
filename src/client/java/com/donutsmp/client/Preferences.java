package com.donutsmp.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.EnumSet;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

final class Preferences {
    private static final Logger LOGGER = Logger.getLogger("DonutSmp");
    private final Path file;
    final EnumSet<Module> enabled = EnumSet.noneOf(Module.class);
    private final Properties presets = new Properties();
    boolean blur = true;
    boolean hud = true;
    boolean wideScan;
    boolean autoDeepslate;
    boolean amber;

    Preferences(Path file) {
        this.file = file;
        if (!Files.exists(file)) return;
        Properties data = new Properties();
        try (var in = Files.newInputStream(file)) {
            data.load(in);
            enabled.addAll(decode(data.getProperty("enabled", "")));
            blur = Boolean.parseBoolean(data.getProperty("blur", "true"));
            hud = Boolean.parseBoolean(data.getProperty("hud", "true"));
            wideScan = Boolean.parseBoolean(data.getProperty("wideScan", "false"));
            autoDeepslate = Boolean.parseBoolean(data.getProperty("autoDeepslate", "false"));
            amber = Boolean.parseBoolean(data.getProperty("amber", "false"));
            for (int slot = 1; slot <= 2; slot++) {
                String key = "preset." + slot;
                if (data.containsKey(key)) presets.setProperty(key, data.getProperty(key));
            }
        } catch (IOException | IllegalArgumentException e) {
            LOGGER.log(Level.WARNING, "Could not read DonutSmp preferences", e);
        }
    }

    boolean active(Module module) { return enabled.contains(module); }
    void toggle(Module module) {
        if (!enabled.remove(module)) enabled.add(module);
        save();
    }

    boolean hasPreset(int slot) { return presets.containsKey("preset." + slot); }
    int presetSize(int slot) { return decode(presets.getProperty("preset." + slot, "")).size(); }
    void savePreset(int slot) { presets.setProperty("preset." + slot, encode()); save(); }
    void loadPreset(int slot) {
        if (!hasPreset(slot)) return;
        enabled.clear();
        enabled.addAll(decode(presets.getProperty("preset." + slot)));
        save();
    }

    void enableExploration() {
        enabled.addAll(EnumSet.of(Module.RTP, Module.VISIBLE_ESP, Module.TRAP, Module.COORDS, Module.WAYPOINT));
        hud = true;
        save();
    }

    int accent() { return amber ? 0xFFFFB477 : 0xFFABEDCC; }

    void save() {
        Properties data = new Properties();
        data.putAll(presets);
        data.setProperty("enabled", encode());
        data.setProperty("blur", Boolean.toString(blur));
        data.setProperty("hud", Boolean.toString(hud));
        data.setProperty("wideScan", Boolean.toString(wideScan));
        data.setProperty("autoDeepslate", Boolean.toString(autoDeepslate));
        data.setProperty("amber", Boolean.toString(amber));
        try {
            Files.createDirectories(file.getParent());
            Path temp = Files.createTempFile(file.getParent(), "donutsmp-", ".tmp");
            try {
                try (var out = Files.newOutputStream(temp)) { data.store(out, "DonutSmp client"); }
                try {
                    Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally { Files.deleteIfExists(temp); }
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Could not save DonutSmp preferences", e);
        }
    }

    private String encode() { return enabled.stream().map(Enum::name).collect(Collectors.joining(",")); }
    private static EnumSet<Module> decode(String value) {
        EnumSet<Module> result = EnumSet.noneOf(Module.class);
        for (String token : value.split(",")) {
            try { result.add(Module.valueOf(token)); }
            catch (IllegalArgumentException ignored) { /* Ignore removed or unknown IDs. */ }
        }
        return result;
    }
}
