# WorldX

Client-side Fabric mod for **Minecraft 26.3** (Java 25, Fabric Loader `>=0.19.5`) that brings MCSR Ranked-style filtered Overworld + Nether world generation directly into Vanilla Singleplayer without requiring Fabric API.

## Features

- **Title Screen Grass Block Button**: Renders Minecraft's authentic 3D `grass_block` item model centered inside a `20x20` button to the right of `Singleplayer`, shifting right automatically if another mod occupies that slot.
- **WorldX Settings Interface**:
  - Top full-width `Enable: OFF/ON` toggle (defaults to `OFF` on fresh install, preserving all filter toggles independently).
  - **General** section with configurable **World Reset** hotkey (`Not Bound` by default; resets the active Singleplayer world in-place using your active WorldX filters or Vanilla RNG when disabled).
  - Scrollable sections for 10 balanced MCSR-friendly Overworld archetypes (`100% / N` equal split when multiple filters are enabled; all default to `OFF`):
    - **Buried Treasure** (`<= 4` chunks, min. 4 iron ingots)
    - **Trial Chambers** (`<= 5` chunks, underground biome check + min. 3 iron ingots / bucket)
    - **Abandoned Camp** (`<= 6` chunks, chest-bearing campsite guaranteed to yield a Bucket or 3+ iron ingots)
    - **Desert Temple** (`<= 6` chunks, min. 3 iron ingots)
    - **Jungle Temple** (`<= 6` chunks, min. 3 iron ingots)
    - **Pillager Outpost** (`<= 7` chunks, footprint biome + Village exclusion check + guaranteed Iron Golem cage & watchtower chest)
    - **Village** (`<= 6` chunks, natural Iron Golem RNG)
    - **Ruined Portal** (`<= 5` chunks, surface guaranteed + nearby iron-bearing structure within 10 chunks)
    - **Ocean Ruins** (`<= 5` chunks, guaranteed Treasure Map to nearby iron or 3+ iron)
    - **Shipwreck** (`<= 4` chunks, ensures treasure/map chest + nearby Buried Treasure)
  - Prioritizes a valid **Bastion Remnant** within `<= 9` Nether chunks radial (`144` blocks of spawn÷8, visible within Pie Chart range and excluding `Basalt Deltas`) for MCSR Nether routing.
- **Auto-Named Worlds & Loading Screen Overlay**: Default world names become `<Filter>: <Seed>`, while the terrain loading screen shows the active filter name at the top and the seed number centered above the progress bar.

## Building

```powershell
$env:JAVA_HOME = 'C:\Users\Taco\.jdks\jdk-25.0.5+8'
.\gradlew.bat clean build --console=plain --no-daemon
```
