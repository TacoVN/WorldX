# WorldX

Client-side Fabric mod for **Minecraft 26.3** (Java 25, Fabric Loader `>=0.19.5`) that brings MCSR Ranked-style filtered Overworld + Nether world generation directly into Vanilla Singleplayer without requiring Fabric API.

## Features

- **Title Screen Grass Block Button**: Composites an isometric Grass Block directly from Minecraft's live block textures (`grass_block_top`, `grass_block_side`, `grass_block_side_overlay`) to the right of `Singleplayer`, shifting right automatically if another mod occupies that slot.
- **Clean Checkbox Interface**:
  - Top `Enable: ON/OFF` toggle (keeps your checked presets saved when toggled off).
  - Symmetric 2-column grid of 10 balanced MCSR-friendly Overworld archetypes (`100% / N` equal split when multiple are checked):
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
  - Also verifies a `Fortress` or `Bastion Remnant` placement exists within `<= 10` Nether chunks of spawn÷8.
- **Auto-Named Worlds & Live Loading Screen**: Default world names become `<Filter>: <Seed>`, while the terrain loading screen shows the active filter at the top, the seed centered above the progress bar, and the live 3D world behind the chunk map once ready.

## Building

```powershell
$env:JAVA_HOME = 'C:\Users\Taco\.jdks\jdk-25.0.5+8'
.\gradlew.bat clean build --console=plain --no-daemon
```
