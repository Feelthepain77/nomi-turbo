# NomiTurbo

> **100% AI-Generated Disclosure:** This entire project—including the C++17 JNI native search engine, deferred HEI loader, binary texture atlas / sprite / HEI metadata caches, GL4ES-safe rendering & slow-class patches, Java/Mixin code, Gradle build scripts, GitHub Actions CI workflow, and this README—was **created 100% with AI**. It is published transparently for personal use and experimentation on **Nomi-CEu (Normal Mode v1.7.7)** running on **Cleanroom**.

A modpack-specific startup accelerator, memory reducer, and GL4ES-friendly rendering optimizer for **Nomi-CEu v1.7.7** on **Cleanroom 1.12.2** (including ARM64 Android launchers such as MojoLauncher / PojavLauncher).

## Verified v1.6 Optimizations

| Patch / Module | Target | Impact |
| :--- | :--- | :--- |
| **Zero-Boot Deferred HEI Loader** *(New in v1.6)* | `mezz.jei.startup.ProxyCommonClient#loadComplete` | Eliminates HEI's entire ~26 s startup from Minecraft boot (`0 ms` at boot, zero HEI RAM on Main Menu). Loads HEI on-demand on the Client thread at `EventPriority.HIGHEST` the first time you open an inventory/container (`FIRST_INVENTORY`) or join a world (`WORLD_JOIN`). |
| **HEI Deterministic OreDict Disk Cache (`NMHM` v1)** *(New in v1.6)* | `mezz.jei.ingredients.IngredientListElement#getOreDictStrings` | Records ingredient OreDict sets keyed by `registryName@meta#nbtHash` into `hei_oredict_meta.bin` on Run #1 and serves them straight from disk on Run #2+. |
| **Minimal HEI Search Trees** *(New in v1.6)* | `config/jei/jei.cfg` | Disables unused `tooltip`, `color`, `creativeTab`, and `resourceId` suffix trees (~100–200 MB RAM saved) while keeping item-name, `@mod`, and `$oredict` search intact. |
| **GL4ES Render & Slow-Class Patches** *(v1.5)* | `TileEntityRendererDispatcher`, `RenderManager`, `Render`, `ParticleManager`, `MathHelper` | TESR distance cap (`32` blocks, preserving `INFINITE_EXTENT_AABB`), entity distance cap (`40` blocks), entity ground-shadow skip, particle cap (`512`), and fast rational `MathHelper.atan2`. |
| **Binary 4096×4096 Texture Atlas Cache (`NMTA` v1)** *(v1.4)* | `TextureMap#loadTextureAtlas` | Snapshots the stitched 4096×4096 atlas + all sprite UVs on Boot #1 (`atlas_textures.bin`); on Boot #2+, uploads the atlas in one shot and reloads only animated sprites. |
| **VintageFix Sprite Discovery Cache (`NMVF` v1)** *(v1.4)* | `VintageFixClient#collectTextures` | Caches VintageFix's 35,622 discovered sprite names (`vf_sprites.bin`) on Boot #1; replays in ~15 ms on Boot #2+ instead of walking 180 JARs (~4.4 s). |
| **HEI EnderIO Tank Filter, Log4j2 `debug.log` Killer & Pack Fixes** | HEI, Log4j2, VintageFix, GregTech, EnderIO, Vanilla | Skips 29,952 EnderIO tank recipes, kills `debug.log` FUSE I/O, silences startup spam, fast-fails 500+ broken models, kills VintageFix background item bake, and disables offline network checks. |

## Configuration (`config/nomiturbo.properties`)

- `heiDeferredStart=true`: removes HEI from boot completely (`0 ms` boot impact).
- `heiDeferredTrigger=FIRST_INVENTORY`: set to `FIRST_INVENTORY` (loads when you first open an inventory/chest/machine) or `WORLD_JOIN` (loads when entering a world).
- `heiMinimalSearchTrees=true`: disables unused HEI suffix trees (`color`, `creativeTab`, `resourceId`, `tooltip`).
- `heiDiskMetaCache=true`: caches HEI ingredient OreDict metadata to `config/nomiturbo/cache/hei_oredict_meta.bin`.
- `cacheTextureAtlas=true` / `cacheVintageFixSprites=true`: binary disk caches for the 4096×4096 texture atlas and VintageFix sprite scan.
- `cullDistantTileEntities=true` (`32.0`) / `cullDistantEntities=true` (`40.0`) / `disableEntityShadows=true` / `maxParticles=512` / `fastMathAtan2=true`.
- `rebuildCache=false`: set to `true` (or delete `config/nomiturbo/cache/`) if you change mods or resource packs.

## License

MIT License — see [LICENSE](LICENSE).
