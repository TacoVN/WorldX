# WorldX

Client-side Fabric mod for **Minecraft 26.3** (Java 25, Fabric Loader `>=0.19.5`) that brings MCSR Ranked-style filtered Overworld world generation directly into Vanilla Singleplayer without requiring Fabric API.

## Features

- **Title Screen Grass Block Button**: Adds a collision-aware `20x20` Grass Block button directly to the right of `Singleplayer`, automatically shifting right if another mod (e.g. Flashback) already occupies that slot.
- **Vanilla-Native Preset Screen**: Tick any combination of modern MCSR Overworld seed archetypes using native Minecraft checkboxes:
  - **Buried Treasure** (`<= 5` chunks from spawn)
  - **Shipwreck** (`<= 5` chunks from spawn, rejecting `*_fronthalf*` templates so both `treasure_chest` and `map_chest` exist, plus a valid nearby Buried Treasure)
  - **Village** (`<= 7` chunks from spawn, natural Iron Golem RNG preserved)
  - **Ruined Portal** (`<= 6` chunks from spawn, surface/above-ground guaranteed)
  - **Desert Temple** (`<= 7` chunks from spawn)
- **MCSR Pool vs. Combined Mode**:
  - **Pool Mode (Default)**: Randomly picks one checked archetype per new world (matching MCSR Ranked).
  - **Combined Mode**: Finds a single seed containing all checked archetypes near spawn.
- **Singleplayer Integration & Vanilla Iron Guarantee**:
  - Whenever any checkbox is enabled and the Singleplayer `Seed` box is left blank (with `Generate Structures` enabled), WorldX runs a multi-threaded exact MC `26.3` `RandomState` + `NoiseSpawnFinder` + `BiomeSource` seed search before creating the world.
  - Preserves Vanilla loot tables while deterministically re-rolling unlucky near-spawn structure chest duds on WorldX-tracked seeds so iron thresholds remain playable (Villages stay 100% untouched Vanilla).

## Building

```powershell
$env:JAVA_HOME = 'C:\Users\Taco\.jdks\jdk-25.0.5+8'
.\gradlew.bat clean build --console=plain --no-daemon
```
