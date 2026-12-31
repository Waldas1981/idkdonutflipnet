package com.donutsmp.client;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

final class LiveTools {
    private static final EnumSet<Module> SCANNERS = EnumSet.of(Module.SUS_CHUNK, Module.CHUNK_PLUS, Module.LUCKY,
            Module.CHUNK, Module.TUNNEL, Module.NETHERITE);
    private static final Pattern STAFF_RANK = Pattern.compile("(?i)\\[(owner|admin|administrator|staff|sr[ ._-]?mod|moderator|mod|helper)\\]");
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final Set<String> STORAGE = Set.of("chest", "trapped_chest", "barrel", "ender_chest", "hopper");
    private static final Set<String> LIGHTS = Set.of("torch", "wall_torch", "lantern", "soul_lantern", "redstone_torch", "redstone_wall_torch");
    private static final Set<String> CONSTRUCTION = Set.of("crafting_table", "furnace", "stone_bricks", "glass", "tinted_glass", "iron_door");
    private static final Set<String> GEODE = Set.of("amethyst_block", "budding_amethyst", "amethyst_cluster", "calcite");
    private static final Set<String> VALUABLES = Set.of("diamond_ore", "deepslate_diamond_ore", "emerald_ore",
            "deepslate_emerald_ore", "gold_ore", "deepslate_gold_ore", "spawner", "trial_spawner");

    record Finding(String label, BlockPos position, long seenAtTick) {
        String line() { return label + "  /  " + coordinates(position); }
    }

    private final Preferences prefs;
    private final EnumMap<Module, Finding> findings = new EnumMap<>(Module.class);
    private ClientLevel level;
    private Vec3 previous;
    private ClientPacketListener connection;
    private final RtpSurvey survey = new RtpSurvey();
    private final DeepslateEntry deepslateEntry = new DeepslateEntry();
    private boolean onDeepslate;
    private List<VisibleMarkers.Target> visibleTargets = List.of();
    private final KeyMapping rtpKey;
    private BlockPos marker;
    private String markerName;
    private boolean cluePinned;
    private List<String> staff = List.of();
    private String trap;
    private long ticks;

    LiveTools(Preferences prefs, KeyMapping rtpKey) {
        this.prefs = prefs;
        this.rtpKey = rtpKey;
    }

    List<VisibleMarkers.Target> visibleTargets(ClientLevel world) {
        return world == level ? visibleTargets : List.of();
    }

    void tick(Minecraft mc) {
        var net = mc.getConnection();
        if (level != mc.level || connection != net) {
            boolean arrived = net != null && net == connection && level != null && mc.level != null
                    && prefs.active(Module.RTP) && survey.phase() == RtpSurvey.Phase.WAITING;
            level = mc.level;
            connection = net;
            if (arrived) survey.arrive();
            else survey.reset();
            deepslateEntry.reset();
            onDeepslate = false;
            visibleTargets = List.of();
            findings.clear();
            previous = null;
            marker = null;
            markerName = null;
            cluePinned = false;
            staff = List.of();
            trap = null;
            ticks = 0;
        }
        LocalPlayer p = mc.player;
        if (p == null || level == null) return;
        ticks++;
        findings.keySet().removeIf(module -> !prefs.active(module));
        if (!prefs.active(Module.STAFF)) staff = List.of();
        else if (ticks % 20 == 1) updateStaff(mc);
        Vec3 now = p.position();
        boolean looking = mc.gui.screen() == null;
        if (!prefs.active(Module.RTP)) {
            survey.reset();
            deepslateEntry.reset();
            onDeepslate = false;
        } else {
            boolean pending = survey.phase() == RtpSurvey.Phase.WAITING;
            int jump = pending ? 16 : 96;
            if (previous != null && now.distanceToSqr(previous) >= jump * jump) survey.arrive();
            // Consume the entry even if a survey is already in progress. Don't queue a second one.
            onDeepslate = onDeepGround(p);
            if (!prefs.autoDeepslate) deepslateEntry.reset();
            else if (looking && deepslateEntry.update(onDeepslate) && startLocalSurvey()) {
                notice(mc, "Deepslate underfoot / local survey started");
            }
            survey.tick(looking);
        }
        previous = now;
        if (!prefs.active(Module.VISIBLE_ESP)) visibleTargets = List.of();
        if (ticks % 6 == 0) trap = prefs.active(Module.TRAP) ? inspectPath(p) : null;
        if (looking && ticks % 8 == 0 && level.hasChunk(p.blockPosition().getX() >> 4, p.blockPosition().getZ() >> 4)
                && (prefs.active(Module.VISIBLE_ESP)
                || survey.phase() == RtpSurvey.Phase.LOOKING || !java.util.Collections.disjoint(prefs.enabled, SCANNERS))) {
            scan(p);
        }
    }

    private boolean onDeepGround(LocalPlayer player) {
        if (!player.onGround() || !level.dimension().identifier().equals(Identifier.withDefaultNamespace("overworld"))) return false;
        BlockPos under = player.blockPosition().below();
        if (under.getY() > 8 || !level.hasChunk(under.getX() >> 4, under.getZ() >> 4)) return false;
        var ground = level.getBlockState(under);
        return ground.is(Blocks.DEEPSLATE) || ground.is(Blocks.INFESTED_DEEPSLATE) || ground.is(Blocks.COBBLED_DEEPSLATE);
    }

    /** The only command send is reached directly from a deliberate button click or shortcut. */
    boolean requestRtp(Minecraft mc) {
        var net = mc.getConnection();
        if (!prefs.active(Module.RTP) || net == null || mc.isLocalServer() || mc.player == null || mc.level == null) return false;
        if (!survey.request()) return false;
        net.sendCommand("rtp");
        notice(mc, "RTP requested once. Follow the server's prompt if one appears.");
        return true;
    }

    boolean canRequestRtp(Minecraft mc) {
        return prefs.active(Module.RTP) && mc.getConnection() != null && !mc.isLocalServer()
                && survey.phase() != RtpSurvey.Phase.WAITING && survey.phase() != RtpSurvey.Phase.LOOKING;
    }

    boolean canScanHere() {
        return prefs.active(Module.RTP) && level != null && survey.phase() != RtpSurvey.Phase.WAITING
                && survey.phase() != RtpSurvey.Phase.LOOKING;
    }

    boolean startLocalSurvey() {
        if (!canScanHere()) return false;
        survey.arrive();
        return true;
    }

    boolean surveyed(SurveyHeading heading) { return survey.checked(heading); }
    boolean hasClue() { return prefs.active(Module.RTP) && survey.strongest() != null; }
    boolean hasMarker() { return marker != null; }

    boolean pinClue() {
        var clue = survey.strongest();
        if (!hasClue() || clue == null) return false;
        marker = new BlockPos(clue.x(), clue.y(), clue.z());
        markerName = clue.name();
        cluePinned = true;
        return true;
    }

    void clearMarker() {
        marker = null;
        markerName = null;
        cluePinned = false;
    }

    private String rtpHint(Minecraft mc) {
        String key = rtpKey.isUnbound() ? "Dashboard > Send /rtp" : rtpKey.getTranslatedKeyMessage().getString() + " sends /rtp once";
        return mc.isLocalServer() ? "Open RTP Base Finder and choose Scan here" : key;
    }

    private String rtpStatus(Minecraft mc) {
        return switch (survey.phase()) {
            case READY -> rtpHint(mc);
            case WAITING -> "Awaiting teleport (" + survey.seconds() + "s) / follow server prompts";
            case LOOKING -> {
                SurveyHeading facing = heading(mc.player);
                SurveyHeading next = survey.nextHeading(facing);
                String cue = facing == null ? "Look toward the horizon" : next == null ? "Check paths and nearby entrances" : "Look " + next;
                yield cue + " / " + survey.directions() + "/8 directions / " + survey.seconds() + "s";
            }
            case FOUND -> "Possible structure / inspect the visible clues";
            case EMPTY -> "No visible clues / " + rtpHint(mc);
            case INCONCLUSIVE -> survey.directions() < 8 ? "Partial survey / " + survey.directions() + "/8 directions viewed"
                    : "Only isolated clues; no visible cluster";
            case TIMED_OUT -> "Teleport not observed / " + rtpHint(mc);
        };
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
        Vec3 horizontal = new Vec3(-forward.z, 0, forward.x);
        // Looking straight up or down still needs a full fan, not 25 copies of one ray.
        Vec3 side = horizontal.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : horizontal.normalize();
        Vec3 up = side.cross(forward).normalize();
        var hits = new LinkedHashMap<BlockPos, BlockHitResult>();
        double[] spread = {-0.36, -0.18, 0, 0.18, 0.36};
        for (double x : spread) {
            for (double y : spread) {
                Vec3 end = eye.add(forward.add(side.scale(x)).add(up.scale(y)).normalize().scale(24));
                var hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
                if (hit.getType() == HitResult.Type.BLOCK) hits.putIfAbsent(hit.getBlockPos(), hit);
            }
        }
        var hints = new ArrayList<VisibleMarkers.Target>();
        var visibleClues = new ArrayList<RtpSurvey.Clue>();
        EnumMap<Module, Finding> nearest = new EnumMap<>(Module.class);
        for (var hit : hits.values()) {
            BlockPos pos = hit.getBlockPos();
            BlockState state = level.getBlockState(pos);
            String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
            boolean underground = !level.canSeeSky(pos.above()) && pos.getY() < 64;
            boolean clue = STORAGE.contains(id) || LIGHTS.contains(id);
            boolean ancient = id.equals("ancient_debris") && level.dimension().identifier().getPath().equals("the_nether");
            boolean valuable = VALUABLES.contains(id);
            boolean geode = underground && GEODE.contains(id);
            if (geode) record(nearest, Module.SUS_CHUNK, "Geode clue", pos, eye);
            if (underground && (clue || prefs.wideScan && CONSTRUCTION.contains(id))) {
                record(nearest, Module.CHUNK_PLUS, displayName(id), pos, eye);
            }
            if (valuable) record(nearest, Module.LUCKY, displayName(id), pos, eye);
            if (underground && clue) record(nearest, Module.CHUNK, "Chunk " + (pos.getX() >> 4) + ", " + (pos.getZ() >> 4), pos, eye);
            RtpSurvey.Kind kind = STORAGE.contains(id) ? RtpSurvey.Kind.STORAGE : LIGHTS.contains(id) ? RtpSurvey.Kind.LIGHT
                    : CONSTRUCTION.contains(id) ? RtpSurvey.Kind.WORKSPACE : null;
            if (kind != null && survey.phase() == RtpSurvey.Phase.LOOKING) {
                visibleClues.add(new RtpSurvey.Clue(kind, pos.getX(), pos.getY(), pos.getZ(), displayName(id)));
            }
            if (prefs.active(Module.VISIBLE_ESP) && (ancient || valuable || geode || kind != null)) {
                var normal = hit.getDirection();
                Vec3 inside = hit.getLocation().add(-normal.getStepX() * .02, -normal.getStepY() * .02, -normal.getStepZ() * .02);
                int color = ancient ? 0xFFFFAC7C : valuable ? 0xFFAEFBE1 : geode ? 0xFFD5B1FF : 0xFFFFD99B;
                hints.add(new VisibleMarkers.Target(pos, inside, displayName(id), color));
            }
            if (prefs.active(Module.TUNNEL) && underground && passage(pos.above())) {
                record(nearest, Module.TUNNEL, "Narrow passage", pos.above(), eye);
            }
            if (ancient) {
                record(nearest, Module.NETHERITE, "Ancient debris", pos, eye);
            }
        }
        findings.putAll(nearest);
        survey.observe(heading(p), visibleClues);
        visibleTargets = hints.stream().sorted(Comparator.comparingDouble(t -> t.point().distanceToSqr(eye))).limit(4).toList();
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
            next.put(module, new Finding(label, pos, ticks));
        }
    }

    List<String> details(Minecraft mc, Module module) {
        if (mc.player == null || mc.level == null) return List.of("Join a world to see live data.");
        if (module == Module.RTP) {
            List<String> status = new ArrayList<>();
            status.add(rtpStatus(mc));
            var clue = survey.strongest();
            if (clue != null) {
                String kinds = survey.evidence().stream().map(RtpSurvey.Clue::name).collect(java.util.stream.Collectors.joining(" + "));
                status.add("Seen: " + kinds);
                status.add("Lead: " + clue.location() + " / " + navigation(mc.player, new BlockPos(clue.x(), clue.y(), clue.z())));
            } else {
                status.add("Only nearby, exposed blocks count as clues.");
            }
            status.add(survey.directions() + "/8 directions viewed · " + survey.count() + " unique clues");
            status.add("Y " + mc.player.blockPosition().getY() + " / " + (onDeepslate ? "Deepslate underfoot" : "No deep deepslate underfoot"));
            return status;
        }
        if (SCANNERS.contains(module)) {
            Finding value = findings.get(module);
            return List.of(value == null ? "Nothing seen yet. Look around with the dashboard closed." : "Last seen: " + value.line());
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
            case VISIBLE_ESP -> visibleTargets.isEmpty() ? List.of("No matching blocks in view.", "Mint: valuables / amber: structures / lilac: geodes")
                    : visibleTargets.stream().map(t -> t.name() + " / " + coordinates(t.block())).toList();
            case TRAP -> List.of(trap == null ? "No immediate hazard detected" : trap);
            case ARMOR -> List.of(armor(p));
            case HEALTH -> List.of((Math.ceil(p.getHealth()) / 2) + " hearts");
            case HUNGER -> List.of(p.getFoodData().getFoodLevel() + " / 20 food points");
            case CONNECTION -> List.of(connection(mc));
            case MARK, WAYPOINT -> List.of(marker == null ? "No position saved in this level" : markerName + " / " + coordinates(marker) + " / " + navigation(p, marker));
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
        if (prefs.active(Module.RTP)) {
            lines.add((onDeepslate ? "Deepslate / " : "RTP / ") + rtpStatus(mc));
            var clue = survey.strongest();
            if (clue != null) lines.add("Lead / " + navigation(p, new BlockPos(clue.x(), clue.y(), clue.z())));
            else if (survey.phase() == RtpSurvey.Phase.INCONCLUSIVE) lines.add("Scan here again, or " + rtpHint(mc));
        }
        if (prefs.active(Module.VISIBLE_ESP) && !visibleTargets.isEmpty()) {
            lines.add("Visible ESP / " + visibleTargets.getFirst().name());
        }
        if (prefs.active(Module.TRAP) && trap != null) lines.add(trap);
        if (prefs.active(Module.HEALTH) && p.getHealth() <= 8) lines.add("Low health / " + (Math.ceil(p.getHealth()) / 2) + " hearts");
        if (prefs.active(Module.ARMOR)) {
            String armor = armor(p);
            if (!armor.equals("No low-durability armor")) lines.add(armor);
        }
        if (prefs.active(Module.HUNGER) && p.getFoodData().getFoodLevel() <= 6) lines.add("Low hunger / cannot sprint");
        if (prefs.active(Module.COORDS)) lines.add(coordinates(p.blockPosition()) + "  /  " + mc.level.dimension().identifier().getPath());
        if (marker != null && (cluePinned || prefs.active(Module.WAYPOINT))) {
            lines.add("Pinned " + markerName + " / " + navigation(p, marker));
        }
        if (prefs.active(Module.FPS)) lines.add(mc.getFps() + " FPS");
        if (prefs.active(Module.CONNECTION)) lines.add(connection(mc));
        if (prefs.active(Module.SESSION)) lines.add("Session / " + session());
        if (prefs.active(Module.STAFF) && !staff.isEmpty()) lines.add(staff.size() + " public staff labels");
        if (prefs.active(Module.SPAWNER)) lines.addAll(details(mc, Module.SPAWNER));
        for (var entry : findings.entrySet()) {
            if (prefs.active(entry.getKey()) && ticks - entry.getValue().seenAtTick() <= 20 * 10) lines.add(entry.getValue().line());
        }
        return lines;
    }

    void mark(Minecraft mc) {
        if (mc.player != null) {
            marker = mc.player.blockPosition();
            markerName = "position";
            cluePinned = false;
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
    private static SurveyHeading heading(LocalPlayer p) {
        if (p == null) return null;
        var look = p.getLookAngle();
        return look.x * look.x + look.z * look.z < .25 ? null : SurveyHeading.fromVector(look.x, look.z);
    }

    private static String navigation(LocalPlayer p, BlockPos destination) {
        var delta = Vec3.atCenterOf(destination).subtract(p.position());
        double flat = Math.hypot(delta.x, delta.z);
        String travel = flat < 1 ? "at this position" : Math.round(flat) + " m " + SurveyHeading.fromVector(delta.x, delta.z);
        int elevation = destination.getY() - p.blockPosition().getY();
        return elevation == 0 ? travel : travel + " / " + Math.abs(elevation) + " m " + (elevation > 0 ? "up" : "down");
    }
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
