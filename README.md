# WorldX

Client-side Fabric mod for **Minecraft 26.3** (Java 25, Fabric Loader `>=0.19.5`) that brings MCSR Ranked-style filtered Overworld world generation directly into Vanilla Singleplayer without requiring Fabric API.

## Features

- **Title Screen Grass Block Button**: Adds a collision-aware `20x20` Grass Block button directly to the right of `Singleplayer`, automatically shifting right if another mod (e.g. Flashback) already occupies that slot.
- **Vanilla-Native Preset Checkboxes**: Tick any combination of 9 MCSR-friendly Overworld seed archetypes using native Minecraft checkboxes:
  - **Buried Treasure** (`<= 5` chunks from spawn, min. 4 iron ingots)
  - **Shipwreck** (`<= 5` chunks from spawn, rejecting `*_fronthalf*` templates so both `treasure_chest` and `map_chest` exist, plus a valid nearby Buried Treasure)
  - **Village** (`<= 7` chunks from spawn, natural Iron Golem RNG preserved)
  - **Ruined Portal** (`<= 6` chunks from spawn, above-ground guaranteed and paired with a nearby iron-bearing structure within 10 chunks)
  - **Desert Temple** (`<= 7` chunks from spawn, min. 3 iron ingots)
  - **Pillager Outpost** (`<= 7` chunks from spawn, respects Village exclusion zone and guarantees an Iron Golem cage + watchtower chest)
  - **Trial Chamber** (`<= 6` chunks from spawn, underground biome check + min. 3 iron ingots / bucket in intersection loot)
  - **Abandoned Camp** (`<= 7` chunks from spawn, guarantees a chest-bearing campsite yielding a Bucket or 3+ iron ingots)
  - **Jungle Temple** (`<= 7` chunks from spawn, min. 3 iron ingots)
- **MCSR Pool vs. Combined Mode**:
  - **Pool Mode (Default)**: Randomly picks one checked archetype per new world (matching MCSR Ranked).
  - **Combined Mode**: Finds a single seed containing all checked archetypes near spawn.
- **Singleplayer Integration**: Whenever any checkbox is enabled and the Singleplayer `Seed` box is left blank (with `Generate Structures` enabled), WorldX runs a multi-threaded exact MC `26.3` seed search before creating the world.

## Building

```powershell
$env:JAVA_HOME = 'C:\Users\Taco\.jdks\jdk-25.0.5+8'
.\gradlew.bat clean build --console=plain --no-daemon
```
