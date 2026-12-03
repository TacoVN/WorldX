# WorldX

Client-side Fabric mod for **Minecraft 26.3** (Java 25, Fabric Loader `>=0.19.5`) that brings MCSR Ranked-style filtered Overworld + Nether world generation directly into Vanilla Singleplayer without requiring Fabric API.

## Features

- **Title Screen Grass Block Button**: Renders Minecraft's authentic 3D `grass_block` item model at native `1:1` Hotbar scale inside a `20x20` button to the right of `Singleplayer`, shifting right automatically if another mod occupies that slot.
- **WorldX Settings Interface**:
  - Top full-width `Enable: OFF/ON` toggle (defaults to `OFF` on fresh install, preserving all filter toggles independently).
  - **General** section with configurable **World Reset** hotkey (`Not Bound` by default; permanently deletes the active Singleplayer world and generates a fresh random seed honoring your active WorldX filters or Vanilla RNG when disabled).
  - **Filtered Seeds**: Balanced 2-column grid for 10 MCSR-friendly Overworld archetypes (`100% / N` equal split when multiple filters are enabled; all default to `OFF`):
    - **Buried Treasure** (`BT`, `<= 4` chunks, min. 4 iron ingots)
    - **Trial Chambers** (`TC`, `<= 5` chunks, underground biome check + min. 3 iron ingots / bucket)
    - **Abandoned Camp** (`AC`, `<= 6` chunks, chest-bearing campsite guaranteed to yield a Bucket or 3+ iron ingots)
    - **Desert Temple** (`DT`, `<= 6` chunks, min. 3 iron ingots)
    - **Jungle Temple** (`JT`, `<= 6` chunks, min. 3 iron ingots)
    - **Pillager Outpost** (`PO`, `<= 7` chunks, footprint biome + Village exclusion check + guaranteed Iron Golem cage & watchtower chest)
    - **Village** (`V`, `<= 6` chunks, natural Iron Golem RNG)
    - **Ruined Portal** (`RP`, `<= 5` chunks, surface guaranteed + `Flint & Steel`/`Fire Charge` & `3+` iron chest + nearby iron-bearing structure within 10 chunks)
    - **Ocean Ruins** (`OR`, `<= 5` chunks, guaranteed Treasure Map to nearby iron or 3+ iron)
    - **Shipwreck** (`S`, `<= 4` chunks, ensures treasure/map chest + nearby Buried Treasure)
  - Verifies an MCSR-style Nether route: a valid **Bastion Remnant** within `<= 9` Nether chunks radial (`144` blocks of spawn÷8, visible in Pie Chart, excluding `Basalt Deltas`) **and** a **Nether Fortress** within `<= 16` chunks of that Bastion.
- **Short-Code Auto-Named Worlds & Minimal Loading Screen**: Default world names become `<Code>: <Seed>` (e.g. `S: -2394839432894`), while the WorldX terrain loading screen displays the active filter name centered on screen with the chunk loading animation anchored in the bottom-left corner.

## Building

```powershell
$env:JAVA_HOME = 'C:\Users\Taco\.jdks\jdk-25.0.5+8'
.\gradlew.bat clean build --console=plain --no-daemon
```
