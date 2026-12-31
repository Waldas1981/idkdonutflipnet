# DonutSmp

A client-side Fabric mod for **Minecraft Java 26.3**. The dashboard follows the supplied dark-glass reference: a category rail, two-column module cards, switches, per-module settings, and a bottom search bar. It runs in the game, not in a browser.

## Build and install

1. Use a **Java 25 JDK**. From this directory run `./gradlew build` (on Windows: `gradlew.bat build`). The first build downloads Gradle and the Minecraft/Fabric dependencies.
2. Install **Fabric Loader 0.20.1 or newer for Minecraft 26.3**. Add Fabric API for 26.3 and the `DonutSmp-1.4.0.jar` in `build/libs/` to the profile's `mods` directory. No server-side install is needed.
3. Join a world and press **`[`**. Use the category rail or **Ctrl+F** to search across all categories. Try `@render #enabled`, `@donut #new`, or `#disabled`. Combine filters with ordinary words, such as `@render #enabled fps`. Click a switch to enable a module, or click its card/gear for details and live status. **Esc** goes back or closes the dashboard. Shortcuts can be rebound in **Options → Controls → Key Binds → DonutSmp**.

The folder button saves or restores two presets. Its **Exploration Quick Start** turns on the main exploration tools and HUD without discarding other choices. The grid lists every module; the gear controls blur, HUD visibility, and mint/amber accents. Toggles start off and persist in `config/donutsmp.properties` under the launcher profile. Session observations and quick markers are not saved to disk.

## Donut modules

| Module | What it does |
| --- | --- |
| Sus Chunk V2 | Records exposed geode clues such as amethyst and calcite. |
| Chunk Finder Better | Checks visible underground structures; Calm and Wide modes use different clues. |
| Lucky Finder | Notifies you of exposed valuable ores and spawners. |
| Staff List | Lists explicit staff labels already visible on the public tab list or its team decorations. |
| Chunk Finder | Records visible underground storage and lights with chunk coordinates. |
| Spawner Order | Counts bones and arrows in your own inventory and lets you copy the tally. |
| Rtp Base Finder | Open its card and choose **Scan here**, or press `J` to request one `/rtp` on a server that supports it. Follow server prompts and the HUD compass to view eight directions. **Pin clue** adds the strongest exposed lead to the HUD with distance, heading and elevation. |
| Tunnel Base Finder | Checks visible underground floor spots for a narrow passage. |
| Netherite Finder | Records exposed ancient debris in the Nether. |
| Anti Trap | Warns about lava or steep drops immediately ahead. It does not stop movement or damage. |

**Auto-survey on deepslate** is an optional switch on the RTP Base Finder card. It starts a local survey after you spend about a second standing on deepslate or cobbled deepslate at Y 8 or lower (measured at the floor block, in the Overworld). It starts only once per visit. Spend four seconds off deep deepslate to rearm it. It doesn’t move your player, run `/rtp`, or send a position to the server.

**Visible ESP** under Render draws first-person brackets over nearby exposed blocks. Mint highlights valuables, orange highlights ancient debris, gold highlights structure clues, and lilac highlights geodes. The markers don’t reveal hidden blocks or players behind walls.

The other categories include armor, health and hunger alerts, ping, FPS, coordinates, a session timer, a local waypoint, and opt-in shortcuts for copying coordinates (`K`) and setting a marker (`M`).

Finders are **line-of-sight clues**, not hidden-base or buried-ore detectors, and natural terrain can trigger them. Staff List cannot reveal hidden staff. The mod never repeats `/rtp` on its own, bypasses server cooldowns, sells items, or interacts with a server economy. DonutSmp is not affiliated with Donut SMP; check the server's rules before using a client mod online.

## Verify

- `./tests/check.sh` checks preference persistence, saved presets, unknown module IDs, module search, RTP survey states, and the deepslate entry trigger without launching Minecraft.
- `./gradlew runClientGameTest` launches a local Minecraft test with Fabric Client GameTest. It needs a desktop display (or Xvfb on Linux). The GitHub workflow also uploads test diagnostics.
- `./gradlew runClient` opens a local dev client. In a test world, open the dashboard with `[`, toggle **Coordinates**, close it, and confirm the HUD shows your position. Set a marker from the **Waypoint** details page and enable it. Reopen the dashboard, search for `better finder`, change its mode, and test a profile save/load. Check the layout at multiple GUI scales and verify settings after a restart.
- Enable **Lucky Finder** in a test world, look at an exposed ore, then face a wall with ore buried behind it. Only the exposed block should create a new observation. Move close to a four-block drop with **Anti Trap** enabled to check the HUD warning.

The included dashboard font is Manrope (SIL Open Font License 1.1; see `src/main/resources/assets/donutsmp/font/OFL-Manrope.txt`).

For a manual RTP test, enable **Rtp Base Finder** in a local test world and use **Scan here**. Put a chest and crafting table near each other and look at both. The HUD should report a possible structure; viewing all eight directions in empty terrain should end with a manual retry prompt, while an incomplete sweep should be marked partial. A heading indicates where you looked, not that every block in that direction was checked. Use **Render → Waypoint → Clear marker** to remove a pin. To test **Visible ESP**, look at an exposed diamond ore, then put an opaque block between you and the ore and verify its bracket disappears.

See [Third-party code and licenses](THIRD_PARTY.md) for source links and the scope of the reused code.
