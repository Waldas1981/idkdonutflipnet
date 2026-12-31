# DonutSmp

A client-side Fabric mod for **Minecraft Java 26.3**. The dashboard follows the supplied dark-glass reference: a category rail, two-column module cards, switches, per-module settings, and a bottom search bar. It runs in the game, not in a browser.

## Build and install

1. Use a **Java 25 JDK**. From this directory run `./gradlew build` (on Windows: `gradlew.bat build`). The first build downloads Gradle and the Minecraft/Fabric dependencies.
2. Install **Fabric Loader 0.20.1 or newer for Minecraft 26.3**. Add Fabric API for 26.3 and `build/libs/DonutSmp-1.0.0.jar` to the profile's `mods` directory. No server-side install is needed.
3. Join a world and press **`[`**. Use the category rail or **Ctrl+F** to search across all categories. Click a switch to enable a module, or click its card/gear for details and live status. **Esc** goes back or closes the dashboard. Shortcuts can be rebound in **Options → Controls → Key Binds → DonutSmp**.

The folder button saves or restores two presets. The grid lists every module; the gear controls blur, HUD visibility, and mint/amber accents. Toggles start off and persist in `config/donutsmp.properties` under the launcher profile. Session observations and quick markers are not saved to disk.

## Donut modules

| Module | What it does |
| --- | --- |
| Sus Chunk V2 | Records exposed geode clues such as amethyst and calcite. |
| Chunk Finder Better | Checks visible underground structures; Calm and Wide modes use different clues. |
| Lucky Finder | Notifies you of exposed valuable ores and spawners. |
| Staff List | Lists explicit staff labels already visible on the public tab list or its team decorations. |
| Chunk Finder | Records visible underground storage and lights with chunk coordinates. |
| Spawner Order | Counts bones and arrows in your own inventory and lets you copy the tally. |
| Rtp Base Finder | Checks for visible clues for 60 seconds after a jump of at least 96 blocks in the same dimension. Use your own teleport or travel method. |
| Tunnel Base Finder | Checks visible underground floor spots for a narrow passage. |
| Netherite Finder | Records exposed ancient debris in the Nether. |
| Anti Trap | Warns about lava or steep drops immediately ahead. It does not stop movement or damage. |

The other categories include armor, health and hunger alerts, ping, FPS, coordinates, a session timer, a local waypoint, and opt-in shortcuts for copying coordinates (`K`) and setting a marker (`M`).

Finders are **line-of-sight clues**, not hidden-base or buried-ore detectors, and natural terrain can trigger them. Staff List cannot reveal hidden staff. The mod doesn't run teleports, sell items, send automated commands, or interact with a server economy. DonutSmp is not affiliated with Donut SMP; check the server's rules before using a client mod online.

## Verify

- `./tests/check.sh` checks preference persistence, saved presets, unknown module IDs, and module search without launching Minecraft.
- `./gradlew runClient` opens a local dev client. In a test world, open the dashboard with `[`, toggle **Coordinates**, close it, and confirm the HUD shows your position. Set a marker from the **Waypoint** details page and enable it. Reopen the dashboard, search for `better finder`, change its mode, and test a profile save/load. Check the layout at multiple GUI scales and verify settings after a restart.
- Enable **Lucky Finder** in a test world, look at an exposed ore, then face a wall with ore buried behind it. Only the exposed block should create a new observation. Move close to a four-block drop with **Anti Trap** enabled to check the HUD warning.

The included dashboard font is Manrope (SIL Open Font License 1.1; see `src/main/resources/assets/donutsmp/font/OFL-Manrope.txt`).
