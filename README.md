# NomiTurbo

> **100% AI-Generated Disclosure:** This entire project—including the C++17 JNI native search engine, Java/Mixin patches, Gradle build scripts, GitHub Actions CI workflow, and this README—was **created 100% with AI**. It is published transparently for personal use and experimentation on **Nomi-CEu (Normal Mode v1.7.7)** running on **Cleanroom**.

A modpack-specific startup accelerator and memory-reduction mod for **Nomi-CEu v1.7.7** on **Cleanroom 1.12.2** (including ARM64 Android launchers such as MojoLauncher / PojavLauncher).

## Verified v1.3 Optimizations

Every Mixin target and runtime optimizer in v1.3 is verified against Nomi-CEu v1.7.7's actual runtime classes and reports what fired at `FMLLoadCompleteEvent`:

| Patch / Module | Verified Target | Impact |
| :--- | :--- | :--- |
| **Log4j2 `DebugFile` Killer & Spam Silencer** *(New in v1.3)* | `org.apache.logging.log4j.core.LoggerContext` (`DebugFile`, `ForgeMicroBlockCBE`, `bonsaitrees`) | Detaches Forge/Cleanroom's `debug.log` appender (preserving `latest.log`) and silences known startup log-spam loggers to eliminate thousands of synchronous Android FUSE disk flushes. |
| **HEI EnderIO Tank Recipe Filter** *(New in v1.3)* | `mezz.jei.startup.ModRegistry#addRecipes(Collection, String)` | Skips registering EnderIO's ~29,950 redundant fluid-tank fill/empty recipes into HEI, slashing `Building recipe registry` time and startup GC churn. |
| **Auto Pack Config Optimizer** *(New in v1.3)* | `config/jei/jei.cfg` + `config/vintagefix.properties` | Automatically sets `S:tooltipSearchMode=DISABLED`, `mixin.dynamic_resources.hide_model_exceptions=true`, and `mixin.jar_discoverer_cache=false` (stops the Java 25 Kryo crash + `jarDiscoverer.cache.errored` write every boot). |
| **HEI `[tooltip]` Accelerator & Disk Cache** | `mezz.jei.ingredients.IngredientListElement#getTooltipStrings` | Cuts HEI's 30s+ `[tooltip]` search tree build to ~2s total (skip mode, `-200 MB` RAM) or serves cached tooltip strings from disk (`hei_tooltips.bin` + C++17 `NMTI` `mmap` index). |
| **Kill VintageFix Background Item Bake** | `org.embeddedt.vintagefix.dynamicresources.ItemBakeThread#run` | Eliminates the 20s background item-baking CPU spike on mobile; items bake lazily on demand via VintageFix's LRU cache. |
| **Fast-Fail Broken Nomi-CEu Models** *(Expanded in v1.3)* | `org.embeddedt.vintagefix.dynamicresources.model.DynamicModelProvider#loadModel` | Short-circuits all variants of known broken models (`enderio:block_painted_*`, `framedcompactdrawers:framed_drawer_controller#*`, `storagedrawers:framingtable#*`, `extrautils2:unstableingots*`, `minecraft:old_wood_slab`, `minecraft:air`, `advancedrocketry:biomechanger`). |
| **Kill Vanilla `SearchTreeManager`** | `net.minecraft.client.util.SearchTreeManager#onResourceManagerReload` | Skips vanilla's redundant Creative/RecipeBook suffix tree build at startup (`~2–4 s` + `~40–60 MB` RAM saved; HEI handles search). |
| **Offline Network Killers** | `ForgeVersion#startVersionCheck`, Draconic Evolution `ContributorHandler$DLThread#run` & `WikiDownloadManager$DownloadThread#run`, `PatreonManager#init`, `ThreadCosmeticsFetcher#run`, `SpecialPeopleFetcher#run` | Cancels offline HTTP/DNS threads cleanly at method head. |
| **GregTech Duplicate Ore-Gen Guard** | `gregtech.api.worldgen.config.WorldGenRegistry#reinitializeRegisteredVeins` | Skips GregTech's redundant PostInit ore-generation config reload. |
| **FTBLib Double Advancement Reload Fix** | `net.minecraft.advancements.AdvancementManager#reload` | Stops `FTBLibAPI.reloadServer()` from reloading all 676 advancements a second time right after `WorldServer.init()`. |

## Native C++17 Engine (`native/`)

- **Binary Format (`NMTI` v1):** Little-endian flat binary file (64-byte header, contiguous lowercased UTF-8 string pool, entry descriptors, sorted 3-byte trigram posting lists) mapped off-heap via `mmap()` / `MapViewOfFile()`.
- **Android Bionic Support:** GitHub Actions cross-compiles `android-aarch64` using the **Android NDK** (`aarch64-linux-android24-clang++`) by default; toggle `build_all_platforms` under **Actions → Run workflow** (or push a `v*` tag) to build all 5 platforms (`android-aarch64`, `linux-x86_64`, `linux-aarch64`, `windows-x86_64`, `macos-aarch64`).

## Configuration (`config/nomiturbo.properties`)

- `disableDebugLogFile=true`: detaches Forge's `debug.log` appender (keeps `latest.log`).
- `silenceStartupLogSpam=true`: silences `ForgeMicroBlockCBE` and `bonsaitrees` missing-entry spam.
- `heiSkipTooltipTree=true`: skips HEI's blocking `[tooltip]` tree completely for maximum startup speed and minimum RAM.
- `heiSkipEnderIOTankRecipes=true`: skips registering ~29,950 EnderIO tank fill/empty recipes in HEI.
- `autoOptimizeVintageFixConfig=true`: enables `hide_model_exceptions` and disables broken Java 25 `jar_discoverer_cache` in `config/vintagefix.properties`.
- `rebuildCache=false`: set to `true` (or delete `config/nomiturbo/cache/`) to force a cache rebuild.

## License

MIT License — see [LICENSE](LICENSE).
