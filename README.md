# WorldX

Client-side Fabric mod for **Minecraft 26.3** (Java 25, Fabric Loader `>=0.19.5`) that brings MCSR Ranked-style filtered Overworld world generation directly into Vanilla Singleplayer without requiring Fabric API.

## Features

- **Title Screen Grass Block Button**: Adds a collision-aware `20x20` Grass Block button directly to the right of `Singleplayer`, automatically shifting right if another mod (e.g. Flashback) already occupies that slot.
- **Vanilla-Native Preset Checkboxes**: Tick any combination of 10 balanced MCSR-friendly Overworld seed archetypes:
  - **Buried Treasure** (`<= 3` chunks from spawn, min. 4 iron ingots)
  - **Shipwreck** (`<= 4` chunks from spawn, rejecting `*_fronthalf*` templates so both `treasure_chest` and `map_chest` exist, plus a nearby Buried Treasure)
  - **Ocean Ruins** (`<= 5` chunks from spawn, guaranteed Treasure Map to nearby Buried Treasure or 3+ iron)
  - **Village** (`<= 6` chunks from spawn, natural Iron Golem RNG)
  - **Ruined Portal** (`<= 5` chunks from spawn, surface guaranteed + paired with a nearby iron-bearing structure within 9 chunks)
  - **Desert Temple** (`<= 6` chunks from spawn, min. 3 iron ingots)
  - **Pillager Outpost** (`<= 7` chunks from spawn, respects Village exclusion zone and guarantees an Iron Golem cage + watchtower chest)
  - **Trial Chamber** (`<= 5` chunks from spawn, underground biome check + min. 3 iron ingots / bucket in intersection loot)
  - **Abandoned Camp** (`<= 6` chunks from spawn, chest-bearing campsite guaranteed to yield a Bucket or 3+ iron ingots)
  - **Jungle Temple** (`<= 6` chunks from spawn, min. 3 iron ingots)
- **Loading Screen Overlay**: Displays the active filter name at the top and the exact world seed (`Seed: ...`) on the Singleplayer terrain loading screen.
- **Zero-Fabric-API Assets & Localization**: Loads textures via `DynamicTexture` and `en_us`/`vi_vn` strings directly from the mod JAR classpath.

## Building

```powershell
$env:JAVA_HOME = 'C:\Users\Taco\.jdks\jdk-25.0.5+8'
.\gradlew.bat clean build --console=plain --no-daemon
```
