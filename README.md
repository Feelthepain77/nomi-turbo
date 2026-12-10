# NomiTurbo

> **100% AI-Generated Disclosure:** This entire project—including the C++17 JNI native search engine, Java/Mixin patches, Gradle build scripts, GitHub Actions CI workflow, and this README—was **created 100% with AI**. It is published transparently for personal use and experimentation on **Nomi-CEu (Normal Mode v1.7.7)** running on **Cleanroom**.

A modpack-specific startup accelerator and memory-reduction mod for **Nomi-CEu v1.7.7** on **Cleanroom 1.12.2** (including ARM64 Android launchers such as MojoLauncher / PojavLauncher).

## Verified v1.1 Optimizations

Every Mixin target in v1.1 is verified against Nomi-CEu v1.7.7's actual runtime classes and reports whether it fired at `FMLLoadCompleteEvent`:

| Patch / Module | Verified Target | Impact |
| :--- | :--- | :--- |
| **HEI `[tooltip]` Accelerator & Disk Cache** | `mezz.jei.ingredients.IngredientListElement#getTooltipStrings` | Cuts HEI's **26.62 s** `[tooltip]` search tree build to **< 0.2 s** (skip mode, `-200 MB` RAM) or serves cached tooltip strings from disk (`hei_tooltips.bin` + C++17 `NMTI` `mmap` index) without firing 30,000 `ItemStack.getTooltip()` calls. |
| **Kill VintageFix Background Item Bake** | `org.embeddedt.vintagefix.dynamicresources.ItemBakeThread#run` | Eliminates the **20.13 s** background item-baking CPU spike on mobile; items bake lazily on demand via VintageFix's existing LRU cache. |
| **Fast-Fail Broken Nomi-CEu Models** | `org.embeddedt.vintagefix.dynamicresources.model.DynamicModelProvider#loadModel` | Short-circuits 225+ known broken models (`enderio:block_painted_*`, `minecraft:old_wood_slab`, `minecraft:air`, `advancedrocketry:biomechanger`) without constructing stacktraces. |
| **Kill Vanilla `SearchTreeManager`** | `net.minecraft.client.util.SearchTreeManager#onResourceManagerReload` | Skips vanilla's redundant Creative/RecipeBook suffix tree build at startup (`~2–4 s` + `~40–60 MB` RAM saved; HEI handles search). |
| **Offline Network Killers** | `ForgeVersion#startVersionCheck`, `SerializationIsBad#readRemoteConfig`, Draconic Evolution `ContributorHandler$DLThread#run` & `WikiDownloadManager$DownloadThread#run`, `PatreonManager#init`, `ThreadCosmeticsFetcher#run` | Cancels offline HTTP/DNS threads and duplicate ArmorPlus cosmetics fetches cleanly at method head. |
| **GregTech Duplicate Ore-Gen Guard** | `gregtech.api.worldgen.config.WorldGenRegistry#reinitializeRegisteredVeins` | Skips GregTech's redundant PostInit ore-generation config reload. |
| **FTBLib Double Advancement Reload Fix** | `net.minecraft.advancements.AdvancementManager#reload` | Stops `FTBLibAPI.reloadServer()` from reloading all 676 advancements a second time right after `WorldServer.init()`. |

## Native C++17 Engine (`native/`)

- **Binary Format (`NMTI` v1):** Little-endian flat binary file (64-byte header, contiguous lowercased UTF-8 string pool, entry descriptors, sorted 3-byte trigram posting lists) mapped off-heap via `mmap()` / `MapViewOfFile()`.
- **Android Bionic Support:** GitHub Actions cross-compiles `android-aarch64` using the **Android NDK** (`aarch64-linux-android24-clang++`) by default; toggle `build_all_platforms` under **Actions → Run workflow** (or push a `v*` tag) to build all 5 platforms (`android-aarch64`, `linux-x86_64`, `linux-aarch64`, `windows-x86_64`, `macos-aarch64`).

## Configuration (`config/nomiturbo.properties`)

- `heiSkipTooltipTree=true` (default): skips HEI's blocking `[tooltip]` tree completely for maximum startup speed and minimum RAM. Set to `false` to keep native `#tooltip` search backed by the `hei_tooltips.bin` disk cache.
- `rebuildCache=false`: set to `true` (or delete `config/nomiturbo/cache/`) to force a cache rebuild.

## Important Runtime Notes

1. **Java 25 + GroovyScript Crash:** If `latest.log` shows `Unsupported class file major version 69` in `Common.groovy`, switch Cleanroom to **Java 21** (or update GroovyScript/Fugue) so Nomi-CEu's `postInit` recipes actually load.
2. **Disable Forge Debug Logging** in your launcher settings (`== Forge Debug Logging is ENABLED ==` slows down I/O).
3. **AppCDS Bonus (Zero Mod Code):** Add `-XX:ArchiveClassesAtExit=nomi.jsa` for one launch, then `-XX:SharedArchiveFile=nomi.jsa` for all future launches to cache JVM class metadata on disk.

## License

MIT License — see [LICENSE](LICENSE).
