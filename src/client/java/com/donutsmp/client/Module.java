package com.donutsmp.client;

import java.util.Locale;

/** The labels describe what the client actually measures, not hidden server data. */
enum Module {
    SUS_CHUNK(Group.DONUT, "Sus Chunk V2", "Flags geode blocks in visible underground terrain.", true,
            "Look around a cave to log exposed amethyst, budding amethyst and calcite. Natural geodes also trigger this clue."),
    CHUNK_PLUS(Group.DONUT, "Chunk Finder Better", "Looks for visible clues in underground shafts.", true,
            "Look around underground for visible structural clues. Calm focuses on storage and lighting; Wide also checks common building blocks."),
    LUCKY(Group.DONUT, "Lucky Finder", "Spot exposed valuables as you explore.", true,
            "Records visible diamond, emerald and gold ores, plus dungeon spawners. It does not predict loot."),
    STAFF(Group.DONUT, "Staff List", "Lists staff ranks already visible in the tab list.", true,
            "Matches public bracketed staff labels such as [Admin] and [Mod]. Labels are server-supplied and are not proof of staff status."),
    CHUNK(Group.DONUT, "Chunk Finder", "Logs visible indicators by chunk.", false,
            "Underground lights and storage are logged with chunk and block coordinates. Observations are not verified bases."),
    SPAWNER(Group.DONUT, "Spawner Order", "Track bones and arrows in your inventory.", false,
            "Tally your current bones and arrows before making a manual order. Does not drop, sell, or move items automatically."),
    RTP(Group.DONUT, "Rtp Base Finder", "Guided sweep with evidence, directions and pins.", false,
            "Scan here or request one /rtp. Follow the HUD to check eight directions. Nearby storage plus another visible clue suggests a possible structure. Pin the lead to navigate back to it."),
    TUNNEL(Group.DONUT, "Tunnel Base Finder", "Recognize narrow passages you can see.", false,
            "Checks visible underground floors for two-block-high passages with opposing walls. Natural passages can also match."),
    NETHERITE(Group.DONUT, "Netherite Finder", "Notifies you when ancient debris is in view.", false,
            "Looks for exposed ancient debris in the Nether only. Will not find buried ore or see through walls."),
    TRAP(Group.DONUT, "Anti Trap", "Warns of lava and sharp drops ahead.", false,
            "Checks your immediate path for lava and drops. It cannot guarantee a safe route or prevent damage."),
    ARMOR(Group.COMBAT, "Armor Condition", "Warns when a piece of armor is almost broken.", false,
            "Shows a warning when equipped armor has 15 percent durability or less."),
    HEALTH(Group.COMBAT, "Low Health", "Highlights when you have four hearts or fewer.", false,
            "Shows a warning at eight health points. Does not use items or change combat."),
    HUNGER(Group.MISC, "Hunger Reminder", "See when you are too hungry to sprint.", false,
            "Shows a warning when the food meter is down to six points."),
    CONNECTION(Group.MISC, "Connection", "Show your current server latency.", false,
            "Reads your own ping from the vanilla player list. Singleplayer is shown as local."),
    COPY(Group.MACROS, "Copy Coordinates", "Copy your position with a single shortcut.", false,
            "Press K to put your current block coordinates on the clipboard. Rebind it in Minecraft Controls."),
    MARK(Group.MACROS, "Quick Marker", "Save a local marker without opening a menu.", false,
            "Press M to save your latest position for this session. Enable Waypoint to see your distance to it."),
    COORDS(Group.RENDER, "Coordinates", "Show your XYZ position and dimension.", false,
            "Draws your current block position and dimension in the dashboard HUD."),
    WAYPOINT(Group.RENDER, "Waypoint", "Display the distance to your latest marker.", false,
            "Save a point from Quick Marker or this card. The distance is shown only in the same dimension."),
    VISIBLE_ESP(Group.RENDER, "Visible ESP", "Highlights exposed ores, geodes and structure clues.", true,
            "Colored brackets mark visible first-person block faces. Mint marks valuables, orange marks ancient debris, gold marks structural clues, and lilac marks geodes. Nothing is drawn through walls."),
    FPS(Group.RENDER, "Frame Rate", "Display the current client frame rate.", false,
            "Shows Minecraft's reported frames per second on the HUD."),
    SESSION(Group.CLIENT, "Session Timer", "Keep track of time in your current world.", false,
            "Measures the time since joining this level; switching dimensions resets the timer.");

    enum Group {
        COMBAT("Combat", "combat"), MISC("Misc", "grid"), MACROS("Macros", "bolt"),
        DONUT("Donut", "donut"), RENDER("Render", "eye"), CLIENT("Client", "client");

        final String name;
        final String icon;
        Group(String name, String icon) { this.name = name; this.icon = icon; }
    }

    final Group group;
    final String title;
    final String description;
    final boolean fresh;
    final String help;

    Module(Group group, String title, String description, boolean fresh, String help) {
        this.group = group;
        this.title = title;
        this.description = description;
        this.fresh = fresh;
        this.help = help;
    }

    boolean matches(String query) {
        var words = (title + " " + description + " " + group.name).toLowerCase(Locale.ROOT);
        for (String token : query.split("\\s+")) if (!words.contains(token)) return false;
        return true;
    }
}
