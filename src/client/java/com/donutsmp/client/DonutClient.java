package com.donutsmp.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.sdl.SDLScancode;

public final class DonutClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        var prefs = new Preferences(FabricLoader.getInstance().getConfigDir().resolve("donutsmp.properties"));
        var group = KeyMapping.Category.register(id("controls"));
        var open = key("open", SDLScancode.SDL_SCANCODE_LEFTBRACKET, group);
        var copy = key("copy", InputConstants.KEY_K, group);
        var mark = key("marker", InputConstants.KEY_M, group);
        var rtp = key("rtp", InputConstants.KEY_J, group);
        var live = new LiveTools(prefs, rtp);
        VisibleMarkers.install(prefs, live);
        ClientTickEvents.END_CLIENT_TICK.register(new ClientTickEvents.EndTick() {
            private boolean rtpHeld;

            @Override public void onEndTick(Minecraft mc) {
                live.tick(mc);
                boolean rtpPressed = rtp.consumeClick();
                while (rtp.consumeClick()) { /* coalesce repeat events */ }
                if (rtpPressed && !rtpHeld && mc.gui.screen() == null) live.requestRtp(mc);
                rtpHeld = rtp.isDown();
                while (open.consumeClick()) {
                    if (mc.gui.screen() == null && mc.player != null) mc.gui.setScreen(new Dashboard(prefs, live, open));
                }
                while (copy.consumeClick()) {
                    if (mc.gui.screen() == null && prefs.active(Module.COPY)) live.copyPosition(mc);
                }
                while (mark.consumeClick()) {
                    if (mc.gui.screen() == null && prefs.active(Module.MARK)) live.mark(mc);
                }
            }
        });
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, id("hud"), (graphics, delta) -> {
            var mc = Minecraft.getInstance();
            if (!prefs.hud || mc.gui.screen() != null) return;
            var lines = live.overlay(mc);
            if (lines.isEmpty()) return;
            int maxLines = Math.max(0, Math.min(lines.size(), (graphics.guiHeight() / 2 - 27) / 13));
            if (maxLines == 0) return;
            var painter = new Glass(graphics, mc.font);
            int w = Math.max(86, lines.subList(0, maxLines).stream().mapToInt(s -> painter.measure(s, false)).max().orElse(0) + 16);
            w = Math.min(w, graphics.guiWidth() - 20);
            if (w < 32) return;
            painter.tile("glass", 8, 8, w, 26 + 13 * maxLines);
            painter.label("DONUTSMP", 16, 16, prefs.accent(), true);
            for (int i = 0; i < maxLines; i++) painter.fit(lines.get(i), 16, 28 + 13 * i, w - 16, Glass.TEXT, false);
        });
    }

    static Identifier id(String path) { return Identifier.fromNamespaceAndPath("donutsmp", path); }

    // Adapted from Fabric API's KeyMappingContextTest (Apache-2.0; see META-INF/licenses).
    private static KeyMapping key(String name, int code, KeyMapping.Category category) {
        return KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.donutsmp." + name, InputConstants.Type.KEYBOARD, code, category),
                KeyMappingContext.IN_GAME);
    }
}
