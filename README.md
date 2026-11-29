# WorldX

Client-side Fabric mod for **Minecraft 26.3** (Java 25, Fabric Loader `>=0.19.5`) that brings MCSR Ranked-style filtered Overworld + Nether world generation directly into Vanilla Singleplayer without requiring Fabric API.

## Features

- **Title Screen Grass Block Button**: Renders Minecraft's authentic 3D `grass_block` item model directly to the right of `Singleplayer`, shifting right automatically if another mod occupies that slot.
- **WorldX Settings Interface**:
  - Top full-width `Enable: OFF/ON` toggle (defaults to `OFF` on fresh install, preserving all filter toggles independently).
  - Scrollable sections for 10 balanced MCSR-friendly Overworld archetypes (`100% / N` equal split when multiple filters are enabled; all default to `OFF`):
    - **Buried Treasure** (`<= 4` chunks, min. 4 iron ingots)
    - **Shipwreck** (`<= 4` chunks, ensures treasure/map chest + nearby Buried Treasure)
    - **Ocean Ruins** (`<= 5` chunks, guaranteed Treasure Map to nearby iron or 3+ iron)
    - **Village** (`<= 6` chunks, natural Iron Golem RNG)
    - **Ruined Portal** (`<= 5` chunks, surface guaranteed + nearby iron-bearing structure within 10 chunks)
    - **Desert Temple** (`<= 6` chunks, min. 3 iron ingots)
    - **Pillager Outpost** (`<= 7` chunks, footprint biome + Village exclusion check + guaranteed Iron Golem cage & watchtower chest)
    - **Trial Chamber** (`<= 5` chunks, underground biome check + min. 3 iron ingots / bucket)
    - **Abandoned Camp** (`<= 6` chunks, chest-bearing campsite guaranteed to yield a Bucket or 3+ iron ingots)
    - **Jungle Temple** (`<= 6` chunks, min. 3 iron ingots)
  - Prioritizes a valid **Bastion Remnant** (`<= 10` Nether chunks of spawn÷8, including Bastion biome check) for MCSR Nether routing.
- **Auto-Named Worlds & Loading Screen Overlay**: Default world names become `<Filter>: <Seed>`, while the terrain loading screen shows the active filter name at the top and the seed number centered above the progress bar.

## Building

```powershell
$env:JAVA_HOME = 'C:\Users\Taco\.jdks\jdk-25.0.5+8'
.\gradlew.bat clean build --console=plain --no-daemon
```
