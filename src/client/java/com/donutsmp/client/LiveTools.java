package com.donutsmp.client;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class LiveTools {
    private static final EnumSet<Module> SCANNERS = EnumSet.of(Module.SUS_CHUNK, Module.CHUNK_PLUS, Module.LUCKY,
            Module.CHUNK, Module.RTP, Module.TUNNEL, Module.NETHERITE);
    private static final Pattern STAFF_RANK = Pattern.compile("(?i)\\[(owner|admin|administrator|staff|sr[ ._-]?mod|moderator|mod|helper)\\]");
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final Set<String> STORAGE = Set.of("chest", "trapped_chest", "barrel", "ender_chest", "hopper");
    private static final Set<String> LIGHTS = Set.of("torch", "wall_torch", "lantern", "soul_lantern", "redstone_torch", "redstone_wall_torch");
    private static final Set<String> CONSTRUCTION = Set.of("crafting_table", "furnace", "stone_bricks", "glass", "tinted_glass", "iron_door");
    private static final Set<String> GEODE = Set.of("amethyst_block", "budding_amethyst", "amethyst_cluster", "calcite");
    private static final Set<String> VALUABLES = Set.of("diamond_ore", "deepslate_diamond_ore", "emerald_ore",
            "deepslate_emerald_ore", "gold_ore", "deepslate_gold_ore", "spawner", "trial_spawner");

    record Finding(String label, BlockPos position) {
        String line() { return label + "  /  " + coordinates(position); }
    }

    private final Preferences prefs;
    private final EnumMap<Module, Finding> findings = new EnumMap<>(Module.class);
    private ClientLevel level;
    private Vec3 previous;
    private BlockPos marker;
    private List<String> staff = List.of();
    private String trap;
    private long ticks, rtpUntil;

    LiveTools(Preferences prefs) { this.prefs = prefs; }

    void tick(Minecraft mc) {
        if (level != mc.level) {
            level = mc.level;
            findings.clear();
            previous = null;
            marker = null;
            staff = List.of();
            trap = null;
            ticks = rtpUntil = 0;
        }
        LocalPlayer p = mc.player;
        if (p == null || level == null) return;
        ticks++;
        findings.keySet().removeIf(module -> !prefs.active(module));
        if (!prefs.active(Module.STAFF)) staff = List.of();
        else if (ticks % 20 == 1) updateStaff(mc);
        Vec3 now = p.position();
        if (!prefs.active(Module.RTP)) rtpUntil = 0;
        else if (previous != null && now.distanceToSqr(previous) >= 96 * 96) {
            rtpUntil = ticks + 1200;
            findings.remove(Module.RTP);
        }
        previous = now;
        if (ticks % 6 == 0) trap = prefs.active(Module.TRAP) ? inspectPath(p) : null;
        if (mc.gui.screen() == null && ticks % 8 == 0 && !java.util.Collections.disjoint(prefs.enabled, SCANNERS)) {
            scan(p);
        }
    }

    private void updateStaff(Minecraft mc) {
        var connection = mc.getConnection();
        if (connection == null) { staff = List.of(); return; }
        List<String> result = new ArrayList<>();
        for (var info : connection.getListedOnlinePlayers()) {
            var display = info.getTabListDisplayName();
            var team = info.getTeam();
            if (display == null && team == null) continue;
            String label = display != null ? display.getString()
                    : team.getPlayerPrefix().getString() + info.getProfile().name() + team.getPlayerSuffix().getString();
            if (STAFF_RANK.matcher(label).find()) result.add(label.strip());
        }
        staff = result.stream().distinct().sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }

    private String inspectPath(LocalPlayer p) {
        Vec3 look = p.getLookAngle();
        Vec3 ahead = p.position().add(new Vec3(look.x, 0, look.z).normalize().scale(1.2));
        BlockPos feet = BlockPos.containing(ahead);
        if (!level.hasChunk(feet.getX() >> 4, feet.getZ() >> 4)) return null;
        if (level.getFluidState(feet).is(FluidTags.LAVA) || level.getFluidState(feet.below()).is(FluidTags.LAVA)) return "Lava ahead";
        if (!p.onGround() || !level.getBlockState(feet).isAir()) return null;
        for (int fall = 1; fall <= 4; fall++) {
            if (!level.getBlockState(feet.below(fall)).isAir()) return null;
        }
        return "Steep drop ahead";
    }

    /** A bounded fan of ordinary line-of-sight raycasts. No chunk requests or wall-penetrating raycasts. */
    private void scan(LocalPlayer p) {
        Vec3 eye = p.getEyePosition();
        Vec3 forward = p.getLookAngle();
        Vec3 side = new Vec3(-forward.z, 0, forward.x).normalize();
        Vec3 up = side.cross(forward);
        Set<BlockPos> hits = new LinkedHashSet<>();
        double[] spread = {-0.36, -0.18, 0, 0.18, 0.36};
        for (double x : spread) {
            for (double y : spread) {
                Vec3 end = eye.add(forward.add(side.scale(x)).add(up.scale(y)).normalize().scale(24));
                var hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
                if (hit.getType() == HitResult.Type.BLOCK) hits.add(hit.getBlockPos());
            }
        }
        EnumMap<Module, Finding> nearest = new EnumMap<>(Module.class);
        for (BlockPos pos : hits) {
            BlockState state = level.getBlockState(pos);
            String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
            boolean underground = !level.canSeeSky(pos.above()) && pos.getY() < 64;
            boolean clue = STORAGE.contains(id) || LIGHTS.contains(id);
            if (underground && GEODE.contains(id)) record(nearest, Module.SUS_CHUNK, "Geode clue", pos, eye);
            if (underground && (clue || prefs.wideScan && CONSTRUCTION.contains(id))) {
                record(nearest, Module.CHUNK_PLUS, displayName(id), pos, eye);
            }
            if (VALUABLES.contains(id)) record(nearest, Module.LUCKY, displayName(id), pos, eye);
            if (underground && clue) record(nearest, Module.CHUNK, "Chunk " + (pos.getX() >> 4) + ", " + (pos.getZ() >> 4), pos, eye);
            if (ticks < rtpUntil && (clue || CONSTRUCTION.contains(id))) record(nearest, Module.RTP, displayName(id), pos, eye);
            if (prefs.active(Module.TUNNEL) && underground && passage(pos.above())) {
                record(nearest, Module.TUNNEL, "Narrow passage", pos.above(), eye);
            }
            if (id.equals("ancient_debris") && level.dimension().identifier().getPath().equals("the_nether")) {
                record(nearest, Module.NETHERITE, "Ancient debris", pos, eye);
            }
        }
        findings.putAll(nearest);
    }

    private boolean passage(BlockPos feet) {
        if (!air(feet) || !air(feet.above()) || air(feet.above(2))) return false;
        return !air(feet.east()) && !air(feet.west()) && (air(feet.north()) || air(feet.south()))
                || !air(feet.north()) && !air(feet.south()) && (air(feet.east()) || air(feet.west()));
    }

    private boolean air(BlockPos pos) { return level.getBlockState(pos).isAir(); }

    private void record(EnumMap<Module, Finding> next, Module module, String label, BlockPos pos, Vec3 eye) {
        if (!prefs.active(module)) return;
        Finding old = next.get(module);
        if (old == null || eye.distanceToSqr(Vec3.atCenterOf(pos)) < eye.distanceToSqr(Vec3.atCenterOf(old.position()))) {
            next.put(module, new Finding(label, pos));
        }
    }

    List<String> details(Minecraft mc, Module module) {
        if (mc.player == null || mc.level == null) return List.of("Join a world to see live data.");
        if (SCANNERS.contains(module)) {
            Finding value = findings.get(module);
            if (module == Module.RTP) {
                var state = ticks < rtpUntil ? ((rtpUntil - ticks + 19) / 20) + "s left in the survey window" : "Waiting for a long jump";
                return value == null ? List.of(state, "No visible clues logged") : List.of(state, value.line());
            }
            return List.of(value == null ? "Nothing seen yet. Look around with the dashboard closed." : value.line());
        }
        var p = mc.player;
        return switch (module) {
            case STAFF -> staff.isEmpty() ? List.of("No explicit public staff labels found.") : staff;
            case SPAWNER -> {
                int bones = 0, arrows = 0;
                var inv = p.getInventory();
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    var stack = inv.getItem(i);
                    if (stack.is(Items.BONE)) bones += stack.getCount();
                    if (stack.is(Items.ARROW)) arrows += stack.getCount();
                }
                yield List.of("Bones: " + bones + "  /  Arrows: " + arrows);
            }
            case TRAP -> List.of(trap == null ? "No immediate hazard detected" : trap);
            case ARMOR -> List.of(armor(p));
            case HEALTH -> List.of((Math.ceil(p.getHealth()) / 2) + " hearts");
            case HUNGER -> List.of(p.getFoodData().getFoodLevel() + " / 20 food points");
            case CONNECTION -> List.of(connection(mc));
            case MARK, WAYPOINT -> List.of(marker == null ? "No position saved in this level" : coordinates(marker) + "  /  " + distance(p));
            case COPY, COORDS -> List.of(coordinates(p.blockPosition()) + "  /  " + mc.level.dimension().identifier().getPath());
            case FPS -> List.of(mc.getFps() + " FPS");
            case SESSION -> List.of(session());
            default -> List.of();
        };
    }

    List<String> overlay(Minecraft mc) {
        List<String> lines = new ArrayList<>();
        if (mc.player == null || mc.level == null) return lines;
        var p = mc.player;
        if (prefs.active(Module.TRAP) && trap != null) lines.add(trap);
        if (prefs.active(Module.HEALTH) && p.getHealth() <= 8) lines.add("Low health / " + (Math.ceil(p.getHealth()) / 2) + " hearts");
        if (prefs.active(Module.ARMOR)) {
            String armor = armor(p);
            if (!armor.equals("No low-durability armor")) lines.add(armor);
        }
        if (prefs.active(Module.HUNGER) && p.getFoodData().getFoodLevel() <= 6) lines.add("Low hunger / cannot sprint");
        if (prefs.active(Module.COORDS)) lines.add(coordinates(p.blockPosition()) + "  /  " + mc.level.dimension().identifier().getPath());
        if (prefs.active(Module.WAYPOINT) && marker != null) lines.add("Marker / " + distance(p));
        if (prefs.active(Module.FPS)) lines.add(mc.getFps() + " FPS");
        if (prefs.active(Module.CONNECTION)) lines.add(connection(mc));
        if (prefs.active(Module.SESSION)) lines.add("Session / " + session());
        if (prefs.active(Module.STAFF) && !staff.isEmpty()) lines.add(staff.size() + " public staff labels");
        if (prefs.active(Module.SPAWNER)) lines.addAll(details(mc, Module.SPAWNER));
        for (var entry : findings.entrySet()) {
            if (prefs.active(entry.getKey()) && (entry.getKey() != Module.RTP || ticks < rtpUntil)) lines.add(entry.getValue().line());
        }
        return lines;
    }

    void mark(Minecraft mc) {
        if (mc.player != null) {
            marker = mc.player.blockPosition();
            notice(mc, "Marker saved / " + coordinates(marker));
        }
    }

    void copyPosition(Minecraft mc) {
        if (mc.player != null) {
            mc.keyboardHandler.setClipboard(coordinates(mc.player.blockPosition()));
            notice(mc, "Coordinates copied");
        }
    }

    private static void notice(Minecraft mc, String value) { mc.gui.hud.setOverlayMessage(Component.literal(value), false); }
    private String distance(LocalPlayer p) { return Math.round(p.position().distanceTo(Vec3.atCenterOf(marker))) + " m away"; }
    private String session() { long sec = ticks / 20; return "%02d:%02d:%02d".formatted(sec / 3600, sec / 60 % 60, sec % 60); }

    private static String armor(LocalPlayer p) {
        for (var slot : ARMOR) {
            var stack = p.getItemBySlot(slot);
            if (stack.isDamageableItem() && (stack.getMaxDamage() - stack.getDamageValue()) * 100 <= stack.getMaxDamage() * 15) {
                return "Armor low / " + stack.getHoverName().getString();
            }
        }
        return "No low-durability armor";
    }

    private static String connection(Minecraft mc) {
        if (mc.isLocalServer()) return "Local session";
        var net = mc.getConnection();
        var info = net == null || mc.player == null ? null : net.getPlayerInfo(mc.player.getUUID());
        return info == null ? "Latency unavailable" : "Ping / " + info.getLatency() + " ms";
    }

    static String coordinates(BlockPos p) { return p.getX() + ", " + p.getY() + ", " + p.getZ(); }
    private static String displayName(String id) { return Character.toUpperCase(id.charAt(0)) + id.substring(1).replace('_', ' '); }
}
