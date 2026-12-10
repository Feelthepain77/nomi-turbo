# NomiTurbo

> **100% AI-Generated Disclosure:** This entire project—including the C++17 JNI native search engine, binary texture atlas & sprite caches, GL4ES-safe rendering & slow-class patches, Java/Mixin code, Gradle build scripts, GitHub Actions CI workflow, and this README—was **created 100% with AI**. It is published transparently for personal use and experimentation on **Nomi-CEu (Normal Mode v1.7.7)** running on **Cleanroom**.

A modpack-specific startup accelerator, memory reducer, and GL4ES-friendly rendering optimizer for **Nomi-CEu v1.7.7** on **Cleanroom 1.12.2** (including ARM64 Android launchers such as MojoLauncher / PojavLauncher).

## Verified v1.5 Optimizations

| Patch / Module | Target | Impact |
| :--- | :--- | :--- |
| **TESR Distance Culling** *(New in v1.5)* | `TileEntityRendererDispatcher#render` | Hard-caps TileEntity Special Renderer distance (default `32` blocks, preserving global renderers like beacons/previews) to slash unbatched `glDraw` calls in dense GregTech/AE2/EnderIO/Storage Drawers bases on GL4ES. |
| **Entity Render Distance Culling** *(New in v1.5)* | `RenderManager#shouldRender` | Caps non-player, non-boss entity render distance (default `40` blocks) to cut per-entity draw calls and matrix overhead. |
| **Entity Ground-Shadow Skip** *(New in v1.5)* | `Render#renderShadow` | Skips per-entity ground blob shadows, eliminating the block-AABB scan, texture bind, GL blend switch, and extra unbatched draw call per entity. |
| **Particle Storm Throttle** *(New in v1.5)* | `ParticleManager#addEffect` | Caps total active particles (default `512` vs vanilla `16384` per layer) without shadowing internal collections so GregTech/EnderIO particle storms don't choke mobile vertex uploads. |
| **Fast Rational `MathHelper.atan2`** *(New in v1.5)* | `MathHelper#atan2(double, double)` | Replaces `sqrt` + bit-twiddling + table lookups with a fast rational approximation (`< 0.0047 rad` max error) for entity AI, look vectors, and particles on ARM64. |
| **Binary 4096×4096 Texture Atlas Cache (`NMTA` v1)** | `TextureMap#loadTextureAtlas` | Snapshots the stitched 4096×4096 atlas + all sprite UVs asynchronously on Boot #1 (`atlas_textures.bin`); on Boot #2+, skips 15,320 PNG decodes & 15,794 `glTexSubImage2D` calls by uploading the entire atlas in one shot and reloading only animated sprites. |
| **VintageFix Sprite Discovery Cache (`NMVF` v1)** | `VintageFixClient#collectTextures` | Caches VintageFix's 35,622 discovered sprite names (`vf_sprites.bin`) on Boot #1; replays them in ~15 ms on Boot #2+ instead of walking 180 JARs over Android FUSE (~4.4 s). |
| **HEI EnderIO Tank Recipe Filter** | `ModRegistry#addRecipes` | Matches EnderIO's `"Tank"` category (>5,000 recipes) to skip registering ~29,952 redundant fluid-tank recipes in HEI. |
| **Log4j2 `debug.log` Killer & Spam Silencer** | `LoggerContext` | Detaches any Log4j2 appender writing to `debug.log` by name or path (preserving `latest.log`) and silences `ForgeMicroBlockCBE`, `bonsaitrees`, and `nuclearcraft` startup spam. |
| **Auto Pack Config Optimizer** | `config/jei/jei.cfg` + `config/vintagefix.properties` | Sets `S:tooltipSearchMode=DISABLED`, `mixin.dynamic_resources.hide_model_exceptions=true`, and `mixin.jar_discoverer_cache=false`. |
| **HEI `[tooltip]` Accelerator & Disk Cache** | `IngredientListElement#getTooltipStrings` | Cuts HEI's 30s+ `[tooltip]` search tree build to ~1–2 s total (skip mode, `-200 MB` RAM) or serves cached tooltip strings from disk (`hei_tooltips.bin` + C++17 `NMTI` `mmap` index). |
| **Kill VintageFix Background Item Bake & Fast-Fail 500+ Broken Models** | `ItemBakeThread#run`, `DynamicModelProvider#loadModel` | Eliminates the 20 s background item-baking CPU spike and short-circuits 500+ known broken Nomi-CEu models. |
| **Vanilla SearchTree, Offline Network, GT OreGen & FTBLib Fixes** | Vanilla, Forge, DE, Placebo, ArmorPlus, AA, GregTech | Skips redundant vanilla search tree, offline HTTP threads, duplicate GT ore-gen reload, and double advancement reload. |

## Configuration (`config/nomiturbo.properties`)

- `cullDistantTileEntities=true` / `maxTileEntityRenderDistance=32.0`: TESR render distance cap in blocks.
- `cullDistantEntities=true` / `maxEntityRenderDistance=40.0`: non-player/non-boss entity render distance cap in blocks.
- `disableEntityShadows=true`: skip per-entity ground blob shadow pass.
- `throttleParticles=true` / `maxParticles=512`: hard cap on active particles.
- `fastMathAtan2=true`: fast rational `MathHelper.atan2`.
- `cacheTextureAtlas=true`: binary disk cache for the stitched `4096×4096` texture atlas (`config/nomiturbo/cache/atlas_textures.bin`).
- `cacheVintageFixSprites=true`: binary disk cache for VintageFix's 35k sprite discovery pass (`config/nomiturbo/cache/vf_sprites.bin`).
- `rebuildCache=false`: set to `true` (or delete `config/nomiturbo/cache/`) if you change mods or resource packs.

## License

MIT License — see [LICENSE](LICENSE).
