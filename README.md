# NomiTurbo

> **100% AI-Generated Disclosure:** This entire project—including the C++17 JNI native search engine, ASM class transformer disk cache, deferred HEI loader, binary texture atlas / sprite / CTM / locale / HEI metadata caches, GL4ES-safe rendering & slow-class patches, Java/Mixin code, Gradle build scripts, GitHub Actions CI workflow, and this README—was **created 100% with AI**. It is published transparently for personal use and experimentation on **Nomi-CEu (Normal Mode v1.7.7)** running on **Cleanroom**.

A modpack-specific startup accelerator, memory reducer, and GL4ES-friendly rendering optimizer for **Nomi-CEu v1.7.7** on **Cleanroom 1.12.2** (including ARM64 Android launchers such as MojoLauncher / PojavLauncher).

## Verified v1.7 Optimizations

| Patch / Module | Target | Impact |
| :--- | :--- | :--- |
| **ASM Class Transformer Disk Cache (`NMTC` v1)** *(New in v1.7)* | `EventSubscriptionTransformer`, `SimpleMixinPatcher`, `SideTransformer`, `LittleTilesTransformer`, `LabsTransformer`, `GregTechTransformer`, `SIBTransformer`, `LibLibTransformer`, `AE2ELTransformer`, `CTMTransformer` | Disk-caches unmodified & transformed class bytecode keyed by `(transformer, className, inputLen, inputCRC32, modsFingerprint)` in `asm_transform_cache.bin`, cutting ~10–12 s of redundant ASM `ClassReader`/`ClassNode` parsing across Constructing & PreInit (including Kotlin/Forgelin, GroovyScript, CraftTweaker, JourneyMap, and LittleTiles). |
| **CTM `.mcmeta` Negative Disk Cache (`NMCM` v1)** *(New in v1.7)* | `team.chisel.ctm.client.util.ResourceUtil#getMetadata` | Caches the ~15,500+ sprites that have no CTM metadata (`ctm_empty_meta.bin`), eliminating thousands of Android FUSE JAR lookups during texture stitch and speeding up `VintageFixSpriteCache` replay from ~4.6 s to ~0.1 s. |
| **Merged Language Table Disk Cache (`NMLC` v1)** *(New in v1.7)* | `net.minecraft.client.resources.Locale#loadLocaleDataFiles` | Disk-caches the merged translation map (`locale_<lang>.bin`) so warm boots skip opening and parsing `.lang` files across 170+ mod JARs. |
| **CraftTweaker & JourneyMap Offline Network Kill** *(New in v1.7)* | `CraftTweaker#lambda$onConstruction$1`, `JourneyMap VersionCheck$1#run`, `journeymap.core.config` | Kills CraftTweaker's `blamejared.com` HTTP check and JourneyMap's CurseForge update thread, and sets `checkUpdates=false` / `announceMod=false` in JourneyMap's config. |
| **Zero-Boot Deferred HEI Loader** *(v1.6)* | `mezz.jei.startup.ProxyCommonClient#loadComplete` & network hooks | Eliminates HEI's entire ~26 s startup from Minecraft boot (`0 ms` at boot, zero HEI RAM on Main Menu). Loads HEI on-demand at `EventPriority.HIGHEST` on first inventory open (`FIRST_INVENTORY`) or world join (`WORLD_JOIN`), with GregTech, Thermal Expansion, and HEI server-connect hooks cleanly deferred. |
| **HEI Deterministic OreDict Disk Cache (`NMHM` v1)** *(v1.6)* | `mezz.jei.ingredients.IngredientListElement#getOreDictStrings` | Records ingredient OreDict sets keyed by `registryName@meta#nbtHash` into `hei_oredict_meta.bin` on Run #1 and serves them from disk on Run #2+. |
| **GL4ES Render & Slow-Class Patches** *(v1.5)* | `TileEntityRendererDispatcher`, `RenderManager`, `Render`, `ParticleManager`, `MathHelper` | TESR distance cap (`32` blocks, preserving `INFINITE_EXTENT_AABB`), entity distance cap (`40` blocks), entity ground-shadow skip, particle cap (`512`), and fast rational `MathHelper.atan2`. |
| **Binary 4096×4096 Texture Atlas Cache (`NMTA` v1)** *(v1.4)* | `TextureMap#loadTextureAtlas` | Snapshots the stitched 4096×4096 atlas + all sprite UVs on Boot #1 (`atlas_textures.bin`); on Boot #2+, restores the entire atlas in ~2 s. |
| **VintageFix Sprite Discovery Cache (`NMVF` v1)** *(v1.4)* | `VintageFixClient#collectTextures` | Caches VintageFix's discovered sprite names (`vf_sprites.bin`) on Boot #1 so subsequent boots skip crawling 170+ JARs. |

## Configuration (`config/nomiturbo.properties`)

- `cacheAsmTransformers=true`: disk-caches pure-function ASM class transformer results (`asm_transform_cache.bin`).
- `cacheCtmMetadata=true`: disk-caches negative Chisel CTM `.mcmeta` lookups (`ctm_empty_meta.bin`).
- `cacheLocaleData=true`: disk-caches the merged `.lang` translation table (`locale_<lang>.bin`).
- `optimizeJourneyMapConfig=true`: disables `checkUpdates` and `announceMod` in `journeymap/config/*/journeymap.core.config`.
- `heiDeferredStart=true` / `heiDeferredTrigger=FIRST_INVENTORY`: defers HEI startup out of boot until first inventory open (or `WORLD_JOIN`).
- `cacheTextureAtlas=true` / `cacheVintageFixSprites=true`: binary disk caches for the 4096×4096 texture atlas and VintageFix sprite scan.
- `rebuildCache=false`: set to `true` (or delete `config/nomiturbo/cache/`) if you change mods or resource packs.

## License

MIT License (100% AI-generated).
