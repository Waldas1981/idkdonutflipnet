package com.donutsmp.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;

final class Dashboard extends Screen {
    private static final int W = 816, H = 502, MAIN = 200, MAIN_W = 616;
    private static final int LIST_TOP = 76, LIST_BOTTOM = 430, STEP = 81;
    private static final int SEARCH_Y = 454, SEARCH_W = 454, SEARCH_X = MAIN;
    private static final Box SEARCH = new Box(SEARCH_X, SEARCH_Y, SEARCH_W, 48);
    private static final Box SEARCH_INPUT = new Box(244, 468, 341, 21);
    private final Preferences prefs;
    private final LiveTools live;
    private final KeyMapping openKey;
    private final List<Action> actions = new ArrayList<>();
    private Module.Group group = Module.Group.DONUT;
    private Module selected;
    private Page page = Page.MODULES;
    private boolean library;
    private EditBox search;
    private ModuleQuery query = ModuleQuery.parse("");
    private double scale, left, top, mx, my, scroll, targetScroll;
    private long lastFrame, toastUntil;
    private String toast = "";
    private String focusId;
    private boolean draggingScroll;
    private int scrollLimit;
    private Box scrollThumb;

    private enum Page { MODULES, DETAILS, PROFILES, SETTINGS }
    private record Box(int x, int y, int w, int h) {
        boolean has(double px, double py) { return px >= x && py >= y && px < x + w && py < y + h; }
        Box clipY(int min, int max) {
            int y0 = Math.max(y, min), y1 = Math.min(y + h, max);
            return new Box(x, y0, w, Math.max(0, y1 - y0));
        }
    }
    private record Action(String id, Box box, Runnable run) {}

    Dashboard(Preferences prefs, LiveTools live, KeyMapping openKey) {
        super(Component.literal("DonutSmp dashboard"));
        this.prefs = prefs;
        this.live = live;
        this.openKey = openKey;
    }

    @Override protected void init() {
        scale = Math.min(width * 0.90 / W, height * 0.86 / H);
        scale = Math.max(scale, 0.05);
        left = (width - W * scale) / 2;
        top = (height - H * scale) / 2;
        var old = search == null ? "" : search.getValue();
        search = new EditBox(font, SEARCH_INPUT.x, SEARCH_INPUT.y, SEARCH_INPUT.w, SEARCH_INPUT.h, Component.literal("Search modules"));
        search.setMaxLength(72);
        search.setBordered(false);
        search.setTextColor(Glass.TEXT);
        search.setValue(old);
        query = ModuleQuery.parse(old);
        search.setResponder(text -> {
            query = ModuleQuery.parse(text);
            scroll = targetScroll = 0;
            page = Page.MODULES;
            focusId = null;
        });
        addWidget(search); // Draw separately in logical dashboard coordinates.
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        if (prefs.blur) extractBlurredBackground(g);
        g.fill(0, 0, width, height, 0x8F080D0D);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        double dt = lastFrame == 0 ? 0.016 : Math.min(0.05, (now - lastFrame) / 1_000_000_000.0);
        lastFrame = now;
        scroll += (targetScroll - scroll) * (1 - Math.exp(-dt * 24));
        if (Math.abs(targetScroll - scroll) < 0.3) scroll = targetScroll;
        mx = localX(mouseX);
        my = localY(mouseY);
        actions.clear();
        scrollThumb = null;
        g.pose().pushMatrix();
        g.pose().translate((float) left, (float) top);
        g.pose().scale((float) scale);
        Glass p = new Glass(g, font);
        sidebar(p);
        toolbar(p, delta);
        panel(p, MAIN, 0, MAIN_W, 442);
        switch (page) {
            case MODULES -> modules(p);
            case DETAILS -> details(p);
            case PROFILES -> profiles(p);
            case SETTINGS -> settings(p);
        }
        if (now < toastUntil) {
            int tw = p.measure(toast, true) + 32;
            p.tile("selected", W - tw - 16, 393, tw, 31);
            p.center(toast, W - tw / 2 - 16, 404, prefs.accent(), true);
        }
        g.pose().popMatrix();
    }

    private void sidebar(Glass p) {
        panel(p, 0, 0, 188, 405);
        panel(p, 0, 417, 188, 85);
        p.tile("selected", 15, 17, 38, 38);
        p.tile("donut", 24, 26, 20, 20);
        p.sized("DonutSmp", 64, 20, 1.55f, Glass.TEXT, true);
        p.label("FABRIC  /  26.3", 65, 40, Glass.QUIET, true);
        p.rect(16, 70, 156, 1, 0x425B6866);
        p.label("MODULES", 19, 83, Glass.QUIET, true);
        int y = 103;
        for (Module.Group tab : Module.Group.values()) {
            Box b = new Box(11, y, 166, 36);
            boolean on = tab == group && !library && search.getValue().isBlank();
            boolean hover = action("category." + tab, b, () -> {
                group = tab;
                search.setValue("");
                library = false;
                show(Page.MODULES);
                scroll = targetScroll = 0;
            });
            if (on || hover) p.tile(on ? "selected" : "card", b.x, b.y, b.w, b.h);
            if (on) p.pill(14, b.y + 10, 3, 16, prefs.accent());
            p.tile(tab.icon, 22, y + 10, 16, 16);
            p.label(tab.name, 49, y + 13, on ? Glass.TEXT : Glass.MUTED, true);
            int count = (int) Arrays.stream(Module.values()).filter(m -> m.group == tab).count();
            p.pill(145, y + 9, 22, 18, on ? 0xFF435750 : 0xFF272F30);
            p.center(Integer.toString(count), 156, y + 13, on ? prefs.accent() : Glass.MUTED, true);
            y += 41;
        }
        p.rect(16, 366, 156, 1, 0x425B6866);
        p.pill(19, 381, 7, 7, prefs.accent());
        p.label("Client-side session", 34, 380, Glass.QUIET, false);
        p.tile("badge", 15, 435, 44, 44);
        String player = minecraft.getGameProfile().name();
        p.sized(player.isEmpty() ? "D" : player.substring(0, 1).toUpperCase(Locale.ROOT), 30, 447, 2.0f, prefs.accent(), true);
        p.fit(player, 69, 435, 105, Glass.TEXT, true);
        String world = minecraft.isLocalServer() ? "Singleplayer" : "Multiplayer";
        p.label(world, 69, 451, Glass.MUTED, false);
        p.pill(69, 470, 6, 6, prefs.accent());
        int enabled = prefs.enabled.size();
        p.label(enabled + (enabled == 1 ? " module active" : " modules active"), 81, 467, Glass.QUIET, false);
    }

    private void toolbar(Glass p, float delta) {
        panel(p, SEARCH.x, SEARCH.y, SEARCH.w, SEARCH.h);
        if (search.isFocused() || SEARCH.has(mx, my)) p.tile("hover", SEARCH.x, SEARCH.y, SEARCH.w, SEARCH.h);
        p.tile("search", 218, 470, 17, 17);
        if (search.getValue().isEmpty() && !search.isFocused()) p.label("Search modules… try @render or #new", SEARCH_INPUT.x, 474, Glass.MUTED, false);
        search.extractRenderState(p.g, (int) mx, (int) my, delta);
        if (search.getValue().isBlank()) {
            p.tile("badge", 594, 466, 49, 24);
            p.center("CTRL F", 618, 473, Glass.MUTED, true);
        } else {
            iconButton(p, "clear", "close", new Box(607, 464, 32, 28), false, () -> search.setValue(""));
        }
        iconButton(p, "profiles", "folder", new Box(664, SEARCH_Y, 44, 48), page == Page.PROFILES, () -> show(Page.PROFILES));
        iconButton(p, "library", "grid", new Box(718, SEARCH_Y, 44, 48), page == Page.MODULES && library, () -> {
            library = !library || page != Page.MODULES;
            search.setValue("");
            show(Page.MODULES);
            scroll = targetScroll = 0;
        });
        iconButton(p, "settings", "settings", new Box(772, SEARCH_Y, 44, 48), page == Page.SETTINGS, () -> show(Page.SETTINGS));
    }

    List<Module> shown() {
        return Arrays.stream(Module.values())
                .filter(m -> !query.isEmpty() ? query.matches(m, prefs.active(m)) : library || m.group == group)
                .toList();
    }

    private void modules(Glass p) {
        List<Module> modules = shown();
        int enabled = (int) modules.stream().filter(prefs::active).count();
        boolean searching = !search.getValue().isBlank();
        header(p, searching ? "Search results" : library ? "All modules" : group.name,
                modules.size() + (modules.size() == 1 ? " module" : " modules") + "  ·  " + enabled + " enabled",
                searching ? "search" : library ? "grid" : group.icon, searching ? "@CATEGORY  /  #ENABLED  /  #NEW" : "MODULE LIBRARY", false);
        scrollLimit = Math.max(0, ((modules.size() + 1) / 2) * STEP - 9 - (LIST_BOTTOM - LIST_TOP));
        targetScroll = Math.min(scrollLimit, Math.max(0, targetScroll));
        scroll = Math.min(scrollLimit, Math.max(0, scroll));
        p.g.enableScissor(MAIN + 12, LIST_TOP, W - 13, LIST_BOTTOM);
        if (modules.isEmpty()) {
            p.tile("badge", 490, 181, 36, 36);
            p.tile("search", 500, 191, 16, 16);
            p.center("No matching modules", 508, 229, Glass.TEXT, true);
            p.center("Try another name or category.", 508, 246, Glass.MUTED, false);
        }
        for (int i = 0; i < modules.size(); i++) {
            int y = LIST_TOP + (i / 2) * STEP - (int) Math.round(scroll);
            if (y + 72 <= LIST_TOP || y >= LIST_BOTTOM) continue;
            card(p, modules.get(i), 215 + (i % 2) * 293, y);
        }
        p.g.disableScissor();
        if (scrollLimit > 0) {
            int rail = LIST_BOTTOM - LIST_TOP;
            int thumb = Math.max(26, rail * rail / (rail + scrollLimit));
            int y = LIST_TOP + (int) Math.round((rail - thumb) * scroll / scrollLimit);
            scrollThumb = new Box(805, y, 4, thumb);
            p.rect(806, LIST_TOP, 2, rail, 0xFF313A3B);
            p.rect(805, y, 4, thumb, 0xFF667774);
        }
    }

    private void card(Glass p, Module m, int x, int y) {
        boolean active = prefs.active(m);
        boolean hovered = my >= LIST_TOP && my < LIST_BOTTOM && new Box(x, y, 283, 72).has(mx, my);
        p.tile(active ? "selected" : hovered ? "hover" : "card", x, y, 283, 72);
        if (active) p.rect(x + 2, y + 23, 2, 26, prefs.accent());
        int maxTitle = m.fresh ? 141 : 182;
        String title = p.trim(m.title, maxTitle, true);
        p.label(title, x + 15, y + 16, Glass.TEXT, true);
        if (m.fresh) {
            int badge = x + 23 + p.measure(title, true);
            p.pill(badge, y + 13, 29, 14, 0xFFFFAD77);
            p.center("NEW", badge + 14, y + 15, 0xFF342016, true);
        }
        p.paragraph(m.description, x + 15, y + 32, 174, 2, Glass.MUTED);
        Box edit = new Box(x + 193, y + 23, 28, 28);
        boolean editHover = action("details." + m, new Box(x, y, 223, 72).clipY(LIST_TOP, LIST_BOTTOM), () -> {
            selected = m;
            show(Page.DETAILS);
        });
        if (editHover) p.tile("badge", edit.x, edit.y, edit.w, edit.h);
        p.tile("settings", edit.x + 7, edit.y + 7, 14, 14);
        Box toggle = new Box(x + 225, y + 16, 49, 40);
        boolean toggleHover = action("toggle." + m, toggle.clipY(LIST_TOP, LIST_BOTTOM), () -> prefs.toggle(m));
        if (toggleHover) p.tile("badge", toggle.x, toggle.y, toggle.w, toggle.h);
        p.toggle(x + 232, y + 26, active, prefs.accent());
    }

    List<String> liveStatus(Module module) { return live.details(minecraft, module); }

    private void details(Glass p) {
        if (selected == null) { show(Page.MODULES); return; }
        var m = selected;
        header(p, m.title, m.group.name + "  /  Module settings", m.group.icon, "", true);
        p.tile("card", 216, 84, 584, 104);
        p.label("ABOUT THIS MODULE", 231, 99, prefs.accent(), true);
        p.paragraph(m.help, 231, 121, 464, m == Module.RTP && prefs.active(m) ? 2 : 4, Glass.MUTED);
        iconToggle(p, "details.toggle", 737, 117, prefs.active(m), () -> prefs.toggle(m));
        if (m == Module.RTP && prefs.active(m)) {
            p.rect(231, 153, 549, 1, 0x60556561);
            p.label("Auto-survey on deepslate", 231, 168, Glass.TEXT, true);
            p.label("Start a local scan when you reach deep deepslate.", 383, 168, Glass.MUTED, false);
            iconToggle(p, "details.autoDeepslate", 737, 155, prefs.autoDeepslate, () -> {
                prefs.autoDeepslate = !prefs.autoDeepslate;
                prefs.save();
            });
        }
        p.tile("rail", 216, 201, 584, 152);
        p.label("LIVE STATUS", 231, 216, prefs.accent(), true);
        List<String> rows = liveStatus(m);
        String inactive = "Module disabled. Enable it to collect observations.";
        boolean needsToggle = m == Module.SUS_CHUNK || m == Module.CHUNK_PLUS || m == Module.LUCKY || m == Module.STAFF
                || m == Module.CHUNK || m == Module.RTP || m == Module.TUNNEL || m == Module.NETHERITE || m == Module.TRAP || m == Module.VISIBLE_ESP;
        if (!prefs.active(m) && needsToggle) rows = List.of(inactive);
        for (int i = 0; i < Math.min(rows.size(), 6); i++) p.fit(rows.get(i), 231, 241 + i * 15, 549, Glass.TEXT, false);
        if (m == Module.RTP && prefs.active(m)) {
            int x = 231;
            for (var heading : SurveyHeading.values()) {
                boolean checked = live.surveyed(heading);
                p.tile(checked ? "selected" : "badge", x, 312, 60, 26);
                p.center(heading.name(), x + 30, 320, checked ? prefs.accent() : Glass.QUIET, true);
                x += 69;
            }
        }
        if (rows.size() > 6) p.label("+ " + (rows.size() - 6) + " more (copy for full list)", 231, 332, Glass.QUIET, false);
        if (!(rows.size() == 1 && rows.getFirst().equals(inactive))) {
            var status = List.copyOf(rows);
            button(p, "details.copy", "Copy status", new Box(216, 367, 116, 31), () -> {
                minecraft.keyboardHandler.setClipboard(String.join("\n", status));
                toast("Copied to clipboard");
            });
        }
        if (m == Module.CHUNK_PLUS) button(p, "details.mode", prefs.wideScan ? "Mode: Wide" : "Mode: Calm", new Box(344, 367, 130, 31), () -> {
            prefs.wideScan = !prefs.wideScan;
            prefs.save();
        });
        if (m == Module.RTP && prefs.active(m)) {
            if (live.canScanHere()) button(p, "details.scan", "Scan here", new Box(343, 367, 104, 31), () -> {
                if (live.startLocalSurvey()) onClose();
            });
            if (live.canRequestRtp(minecraft)) button(p, "details.rtp", "Send /rtp once", new Box(455, 367, 108, 31), () -> {
                onClose();
                live.requestRtp(minecraft);
            });
            if (live.hasClue()) button(p, "details.pin", "Pin clue", new Box(571, 367, 103, 31), () -> {
                if (live.pinClue()) toast("Clue pinned to your HUD");
            });
            button(p, "details.visible", prefs.active(Module.VISIBLE_ESP) ? "Markers: On" : "Markers: Off",
                    new Box(682, 367, 118, 31), () -> prefs.toggle(Module.VISIBLE_ESP));
        }
        if (m == Module.WAYPOINT || m == Module.MARK) button(p, "details.mark", "Mark position", new Box(344, 367, 130, 31), () -> {
            live.mark(minecraft);
            toast("Position saved");
        });
        if (m == Module.WAYPOINT && live.hasMarker()) button(p, "details.clear", "Clear marker", new Box(486, 367, 130, 31), () -> {
            live.clearMarker();
            toast("Marker cleared");
        });
    }

    private void profiles(Glass p) {
        header(p, "Profiles", "Save and restore your favorite module setups", "folder", "", true);
        for (int slot = 1; slot <= 2; slot++) {
            final int n = slot;
            int y = 84 + (slot - 1) * 81;
            p.tile("card", 216, y, 584, 69);
            p.sized("Preset " + slot, 232, y + 13, 1.12f, Glass.TEXT, true);
            p.label(prefs.hasPreset(slot) ? prefs.presetSize(slot) + " enabled modules saved" : "Empty slot", 232, y + 35, Glass.MUTED, false);
            button(p, "profile.save." + slot, "Save current", new Box(548, y + 19, 122, 31), () -> {
                prefs.savePreset(n);
                toast("Preset " + n + " saved");
            });
            if (prefs.hasPreset(slot)) button(p, "profile.load." + slot, "Load", new Box(680, y + 19, 102, 31), () -> {
                prefs.loadPreset(n);
                toast("Preset " + n + " loaded");
            });
        }
        p.tile("selected", 216, 246, 584, 86);
        p.label("EXPLORATION QUICK START", 232, 261, prefs.accent(), true);
        p.paragraph("Turn on RTP Base Finder, Visible ESP, Anti Trap, Coordinates and Waypoint. Restores the HUD without changing your other module choices.", 232, 283, 390, 3, Glass.MUTED);
        button(p, "profile.explore", "Enable tools", new Box(659, 272, 123, 33), () -> {
            prefs.enableExploration();
            toast("Exploration tools and HUD enabled");
        });
        p.label("Quick Start does not send commands or start a teleport.", 232, 349, Glass.QUIET, false);
    }

    private void settings(Glass p) {
        header(p, "Client settings", "Personalize the dashboard and in-game HUD", "settings", "", true);
        setting(p, "blur", "Frosted backdrop", "Blur the world behind the dashboard. Uses Minecraft's menu blur strength.", 84, prefs.blur,
                () -> prefs.blur = !prefs.blur);
        setting(p, "hud", "In-game HUD", "Show live readouts and module alerts while playing.", 151, prefs.hud, () -> prefs.hud = !prefs.hud);
        setting(p, "accent", "Amber accent", "Switch dashboard highlights from mint to warm amber.", 218, prefs.amber, () -> prefs.amber = !prefs.amber);
        p.tile("rail", 216, 285, 584, 76);
        p.label("KEYBOARD SHORTCUTS", 232, 300, prefs.accent(), true);
        p.fit(openKey.getTranslatedKeyMessage().getString() + "  Dashboard    ·    Ctrl+F  Search    ·    Esc  Back", 232, 320, 547, Glass.TEXT, false);
        p.label("Rebind DonutSmp shortcuts under Options > Controls > Key Binds.", 232, 339, Glass.MUTED, false);
    }

    private void setting(Glass p, String id, String title, String description, int y, boolean on, Runnable change) {
        p.tile("card", 216, y, 584, 58);
        p.label(title, 232, y + 13, Glass.TEXT, true);
        p.label(description, 232, y + 32, Glass.MUTED, false);
        iconToggle(p, id, 737, y + 13, on, () -> { change.run(); prefs.save(); });
    }

    private void header(Glass p, String title, String subtitle, String icon, String note, boolean back) {
        p.tile("badge", 217, 15, 38, 38);
        p.tile(icon, 227, 25, 18, 18);
        p.sized(title, 268, 17, 1.76f, Glass.TEXT, true);
        p.label(subtitle, 269, 40, Glass.MUTED, false);
        p.rect(214, 64, 588, 1, 0x60626D6D);
        if (!note.isEmpty()) p.label(note, 789 - p.measure(note, true), 30, Glass.QUIET, true);
        if (back) button(p, "back", "Back", new Box(748, 21, 50, 26), () -> show(Page.MODULES));
    }

    private void panel(Glass p, int x, int y, int w, int h) {
        p.tile("shadow", x - 3, y + 3, w + 6, h + 3);
        p.tile("glass", x, y, w, h);
    }

    private void iconButton(Glass p, String id, String sprite, Box b, boolean on, Runnable run) {
        boolean hover = action(id, b, run);
        p.tile(on ? "selected" : hover ? "hover" : "glass", b.x, b.y, b.w, b.h);
        p.tile(sprite, b.x + b.w / 2 - 8, b.y + b.h / 2 - 8, 16, 16);
    }
    private void iconToggle(Glass p, String id, int x, int y, boolean on, Runnable run) {
        boolean hover = action(id, new Box(x, y, 48, 32), run);
        if (hover) p.tile("badge", x, y, 48, 32);
        p.toggle(x + 6, y + 6, on, prefs.accent());
    }
    private void button(Glass p, String id, String text, Box b, Runnable run) {
        p.tile(action(id, b, run) ? "hover" : "badge", b.x, b.y, b.w, b.h);
        p.center(text, b.x + b.w / 2, b.y + (b.h - 10) / 2, Glass.TEXT, true);
    }
    private boolean action(String id, Box b, Runnable run) {
        if (b.h <= 0) return false;
        actions.add(new Action(id, b, run));
        return b.has(mx, my) || id.equals(focusId);
    }

    private void show(Page page) {
        this.page = page;
        setFocused(null);
        focusId = null;
        draggingScroll = false;
    }

    private void toast(String value) {
        toast = value;
        toastUntil = System.nanoTime() + 2_000_000_000L;
    }

    private double localX(double x) { return (x - left) / scale; }
    private double localY(double y) { return (y - top) / scale; }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
        double x = localX(event.x()), y = localY(event.y());
        focusId = null;
        if (page == Page.MODULES && scrollThumb != null && x >= 801 && x < 814 && y >= LIST_TOP && y < LIST_BOTTOM) {
            draggingScroll = true;
            scrollTo(y);
            return true;
        }
        for (int i = actions.size() - 1; i >= 0; i--) {
            Action action = actions.get(i);
            if (action.box.has(x, y)) {
                setFocused(null);
                action.run.run();
                return true;
            }
        }
        if (SEARCH.has(x, y)) {
            page = Page.MODULES;
            setFocused(search);
            if (SEARCH_INPUT.has(x, y)) search.mouseClicked(localMouse(event), doubleClick);
            return true;
        }
        setFocused(null);
        return true;
    }

    private MouseButtonEvent localMouse(MouseButtonEvent event) {
        return new MouseButtonEvent(localX(event.x()), localY(event.y()), new MouseButtonInfo(event.button(), 0));
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (draggingScroll) { scrollTo(localY(event.y())); return true; }
        if (search.isFocused()) return search.mouseDragged(localMouse(event), dx / scale, dy / scale);
        return false;
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingScroll) { draggingScroll = false; return true; }
        if (search.isFocused()) return search.mouseReleased(localMouse(event));
        return false;
    }

    private void scrollTo(double y) {
        if (scrollThumb == null) return;
        int travel = LIST_BOTTOM - LIST_TOP - scrollThumb.h;
        double value = (y - LIST_TOP - scrollThumb.h / 2.0) / travel;
        scroll = targetScroll = scrollLimit * Math.clamp(value, 0.0, 1.0);
    }

    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (page != Page.MODULES || !new Box(MAIN, LIST_TOP, MAIN_W, LIST_BOTTOM - LIST_TOP).has(localX(x), localY(y))) return false;
        targetScroll = Math.clamp(targetScroll - dy * 52, 0, scrollLimit);
        focusId = null;
        return true;
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_F && event.hasControlDown()) {
            page = Page.MODULES;
            focusId = null;
            setFocused(search);
            return true;
        }
        if (event.isEscape()) {
            if (page != Page.MODULES) show(Page.MODULES);
            else if (search.isFocused()) setFocused(null);
            else onClose();
            return true;
        }
        if (openKey.matches(event) && !search.isFocused()) { onClose(); return true; }
        if (event.isCycleFocus()) {
            focusNext(minecraft.hasShiftDown() ? -1 : 1);
            return true;
        }
        if (event.isConfirmation() && focusId != null) {
            for (Action action : actions) {
                if (action.id.equals(focusId)) { action.run.run(); return true; }
            }
        }
        if (page == Page.MODULES && !search.isFocused()) {
            if (event.key() == InputConstants.KEY_PAGEUP || event.key() == InputConstants.KEY_PAGEDOWN) {
                targetScroll = Math.clamp(targetScroll + (event.key() == InputConstants.KEY_PAGEUP ? -1 : 1) * (LIST_BOTTOM - LIST_TOP - STEP), 0, scrollLimit);
                focusId = null;
                return true;
            }
        }
        return super.keyPressed(event);
    }

    private void focusNext(int step) {
        int i = -1;
        for (int n = 0; n < actions.size(); n++) if (actions.get(n).id.equals(focusId)) { i = n; break; }
        if (i == -1 && !search.isFocused()) i = step > 0 ? -1 : actions.size();
        else if (search.isFocused() && step < 0) i = actions.size();
        i += step;
        if (i < 0 || i >= actions.size()) {
            setFocused(search);
            focusId = null;
        } else {
            setFocused(null);
            focusId = actions.get(i).id;
        }
    }

    @Override public void onClose() { minecraft.gui.setScreen(null); }
}
