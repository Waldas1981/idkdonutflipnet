package com.donutsmp.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.world.level.block.Blocks;
import org.lwjgl.sdl.SDLScancode;

public final class DonutClientGameTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        System.out.println("DONUT_TEST: opening a local test world");
        var config = FabricLoader.getInstance().getConfigDir().resolve("donutsmp.properties");
        try (var world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            context.waitFor(mc -> mc.player != null && mc.player.onGround() && mc.gui.screen() == null);
            var input = context.getInput();
            input.pressKey(SDLScancode.SDL_SCANCODE_LEFTBRACKET);
            context.waitForScreen(Dashboard.class);
            System.out.println("DONUT_TEST: dashboard opened");
            context.takeScreenshot("donutsmp-dashboard");

            input.holdControl();
            input.pressKey(InputConstants.KEY_F);
            input.releaseControl();
            input.typeChars("better finder");
            context.waitFor(mc -> ((Dashboard) mc.gui.screen()).shown().equals(java.util.List.of(Module.CHUNK_PLUS)));
            click(context, 471, 112);
            check(new Preferences(config).active(Module.CHUNK_PLUS), "click saves the filtered module toggle");

            // Return to Donut, open the RTP dossier, and enable local terrain automation via the actual UI.
            click(context, 78, 244);
            click(context, 265, 350);
            click(context, 758, 132);
            click(context, 758, 169);
            var saved = new Preferences(config);
            check(saved.active(Module.RTP) && saved.autoDeepslate, "module switch and automatic terrain option saved");
            System.out.println("DONUT_TEST: search and settings persisted");
            context.takeScreenshot("donutsmp-survey-settings");
            input.pressKey(SDLScancode.SDL_SCANCODE_LEFTBRACKET);
            context.waitForScreen(null);

            var pos = context.computeOnClient(mc -> mc.player.blockPosition());
            check(pos.below().getY() <= 8, "test flat world starts at deepslate depth");
            var chest = pos.offset(-1, 1, 4);
            var workbench = pos.offset(1, 1, 4);
            world.getServer().runOnServer(server -> {
                var level = world.getConnection().getServerLevel();
                level.setBlockAndUpdate(pos.below(), Blocks.DEEPSLATE.defaultBlockState());
                level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
                level.setBlockAndUpdate(workbench, Blocks.CRAFTING_TABLE.defaultBlockState());
            });
            context.waitFor(mc -> mc.level.getBlockState(workbench).is(Blocks.CRAFTING_TABLE));
            context.runOnClient(mc -> {
                mc.player.setYRot(0);
                mc.player.setXRot(0);
            });
            context.waitTicks(50);
            input.pressKey(SDLScancode.SDL_SCANCODE_LEFTBRACKET);
            context.waitForScreen(Dashboard.class);
            context.runOnClient(mc -> {
                var rows = ((Dashboard) mc.gui.screen()).liveStatus(Module.RTP);
                check(rows.stream().anyMatch(s -> s.contains("Deepslate underfoot")), "deepslate detected in a real world");
                check(rows.stream().anyMatch(s -> s.contains("Possible structure")), "survey discovers the two visible test clues: " + rows);
            });
            click(context, 265, 350);
            context.takeScreenshot("donutsmp-survey-result");
            System.out.println("DONUT_TEST: live survey passed");
        }
    }

    private static void click(ClientGameTestContext context, int x, int y) {
        // Fabric Client GameTest normally advances ticks without extracting screen frames.
        context.takeScreenshot("interaction-" + x + "-" + y);
        context.runOnClient(mc -> {
            var screen = (Dashboard) mc.gui.screen();
            double scale = Math.min(screen.width * 0.90 / 816, screen.height * 0.86 / 502);
            double left = (screen.width - 816 * scale) / 2;
            double top = (screen.height - 502 * scale) / 2;
            screen.mouseClicked(new MouseButtonEvent(left + x * scale, top + y * scale,
                    new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
        });
    }

    private static void check(boolean found, String description) {
        if (!found) throw new AssertionError(description);
    }
}
