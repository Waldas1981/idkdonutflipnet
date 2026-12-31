package com.donutsmp.client;

import java.util.ArrayList;
import java.util.List;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Draws depth-tested corner brackets centered on exposed block faces. */
final class VisibleMarkers {
    record Target(BlockPos block, Vec3 point, String name, int color) {}
    private record Marker(Vec3 center, Direction face, int color) {}
    private static final RenderStateDataKey<List<Marker>> MARKERS = RenderStateDataKey.create(() -> "donutsmp:visible_markers");

    static void install(Preferences prefs, LiveTools live) {
        LevelExtractionEvents.END_EXTRACTION.register(context -> {
            var mc = Minecraft.getInstance();
            if (!prefs.active(Module.VISIBLE_ESP) || mc.player == null || mc.gui.screen() != null
                    || mc.gui.hud.isHidden() || !mc.options.getCameraType().isFirstPerson()) {
                context.levelState().setData(MARKERS, List.of());
                return;
            }
            var p = mc.player;
            var eye = p.getEyePosition();
            var forward = p.getLookAngle();
            List<Marker> frame = new ArrayList<>(4);
            for (Target target : live.visibleTargets(context.level())) {
                Vec3 to = target.point().subtract(eye);
                if (to.lengthSqr() > 25 * 25 || to.normalize().dot(forward) < 0.7) continue;
                // Re-clip each render extraction so cached hints never mark a now-obscured face.
                var hit = context.level().clip(new ClipContext(eye, target.point(), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
                if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(target.block())) {
                    Direction normal = hit.getDirection();
                    Vec3 center = hit.getLocation().add(normal.getStepX() * 0.012, normal.getStepY() * 0.012, normal.getStepZ() * 0.012);
                    frame.add(new Marker(center, normal, target.color()));
                }
            }
            context.levelState().setData(MARKERS, List.copyOf(frame));
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
            List<Marker> frame = context.levelState().getData(MARKERS);
            if (frame == null || frame.isEmpty()) return;
            var camera = context.levelState().cameraRenderState.pos;
            var pose = context.poseStack();
            for (Marker marker : frame) {
                pose.pushPose();
                pose.translate(marker.center.x - camera.x, marker.center.y - camera.y, marker.center.z - camera.z);
                context.submitNodeCollector().submitCustomGeometry(pose, RenderTypes.debugFilledBox(),
                        (matrix, vertices) -> brackets(matrix, vertices, marker));
                pose.popPose();
            }
        });
    }

    private static void brackets(PoseStack.Pose pose, VertexConsumer vertices, Marker marker) {
        for (int x : new int[]{-1, 1}) {
            for (int y : new int[]{-1, 1}) {
                // Four corners, two short perpendicular strokes each.
                quad(pose, vertices, marker, x * .24f, y * .24f, x * .11f, y * .21f);
                quad(pose, vertices, marker, x * .24f, y * .21f, x * .21f, y * .11f);
            }
        }
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer vertices, Marker marker, float x1, float y1, float x2, float y2) {
        float a = Math.min(x1, x2), b = Math.min(y1, y2), c = Math.max(x1, x2), d = Math.max(y1, y2);
        if (marker.face == Direction.EAST || marker.face == Direction.DOWN || marker.face == Direction.NORTH) {
            vertex(pose, vertices, marker, a, b); vertex(pose, vertices, marker, a, d);
            vertex(pose, vertices, marker, c, d); vertex(pose, vertices, marker, c, b);
        } else {
            vertex(pose, vertices, marker, a, b); vertex(pose, vertices, marker, c, b);
            vertex(pose, vertices, marker, c, d); vertex(pose, vertices, marker, a, d);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer vertices, Marker marker, float u, float v) {
        switch (marker.face.getAxis()) {
            case X -> vertices.addVertex(pose, 0, v, u).setColor(marker.color);
            case Y -> vertices.addVertex(pose, v, 0, u).setColor(marker.color);
            case Z -> vertices.addVertex(pose, u, v, 0).setColor(marker.color);
        }
    }
}
