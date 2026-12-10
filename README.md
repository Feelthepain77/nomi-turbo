# NomiTurbo

> **100% AI-Generated Disclosure:** This entire project—including the C++17 JNI native search engine, Java/Mixin patches, Gradle build scripts, GitHub Actions CI workflow, and this README—was **created 100% with AI**. It is shared transparently for personal use and experimentation on **Nomi-CEu (Normal Mode v1.7.7)** running on **Cleanroom**.

A modpack-specific startup accelerator and memory-reduction mod for **Nomi-CEu v1.7.7** on **Cleanroom 1.12.2** (including ARM64 Android launchers such as MojoLauncher / PojavLauncher).

Generic 1.12.2 performance tweaks are already handled by VintageFix, LoliASM, Universal Tweaks, Alfheim, and Fugue. NomiTurbo v1 targets the exact remaining bottlenecks profiled from Nomi-CEu's launch log using **disk-backed binary caches**, an **off-heap C++17 `mmap` search engine via JNI**, **LRU query caching**, and **surgical Mixin patches**.

## Profiled Bottlenecks Targeted (v1)

From profiling Nomi-CEu v1.7.7 on Cleanroom `0.7.18-alpha` (204s baseline boot):

| Bottleneck | Baseline Cost | NomiTurbo v1 Strategy |
| :--- | :--- | :--- |
| **HEI `[tooltip]` Search Tree** | `26.62 s` (blocking main thread) + high heap usage | **C++17 `mmap` binary trigram index (`NMTI` v1)** built once to disk and queried off-heap via JNI, backed by a bounded Java **LRU query cache** (with automatic pure-Java `MappedByteBuffer` fallback). |
| **VintageFix `DynamicModelProvider` NPE Spam** | `225+` stacktraces during `ModelBakeEvent` & `20.13 s` item bake | Fast-fails known broken Nomi-CEu model locations (`enderio:block_painted_*`, `minecraft:old_wood_slab`, `minecraft:air`, `advancedrocketry:biomechanger`) without constructing stacktraces. |
| **GregTech OreDict Registration** | `~11 s` | Binary dump (`oredict.bin`) of `OreDictionary` tables after first boot; bulk-hydrates internal tables via Mixin accessors on subsequent launches. |
| **Offline Network Threads & Timeouts** | `~3–8 s` | Cancels offline HTTP/DNS calls at method head (`ForgeVersion.startVersionCheck`, `SerializationIsBad.readRemoteConfig`, Draconic Evolution `ContributorHandler$DLThread` & `WikiDownloadManager$DownloadThread`). |
| **FTBLib Double Advancement Reload** | Double-loads 676 advancements + 18 NuclearCraft errors on world join | Intercepts the duplicate `AdvancementManager.reload()` triggered by `FTBLibAPI.reloadServer` right after `WorldServer.init()`. |

## Native C++17 Engine (`native/`)

To keep the HEI search index **completely off the JVM heap** (critical on 2–3 GB mobile heaps) with zero GC pressure:

- **Binary Format (`NMTI` v1):** Little-endian flat binary file containing a 64-byte header, contiguous lowercased UTF-8 string pool, entry descriptor table, and sorted 3-byte trigram posting lists.
- **Zero-Copy Read:** Mapped directly into virtual address space via `mmap()` (POSIX / Linux / Android / macOS) or `MapViewOfFile()` (Windows).
- **Query Path:** 3+ character queries intersect up to 4 smallest sorted trigram posting lists in C++ and verify exact multi-token AND matches directly over `mmap`'d memory; 1–2 character queries run a tight linear scan. Results are cached in a bounded Java LRU cache (`heiLruCacheSize = 128` by default).
- **Android Bionic Support:** Standard `aarch64-linux-gnu` binaries link against `glibc` and fail on Android. The GitHub Actions workflow cross-compiles a dedicated `android-aarch64` `.so` using the **Android NDK** (`aarch64-linux-android24-clang++`) alongside `linux-x86_64`, `linux-aarch64`, `windows-x86_64`, and `macos-aarch64`, bundling all binaries into `META-INF/natives/`.

## Important Runtime Notes for Nomi-CEu on Cleanroom

1. **Java 25 + GroovyScript Crash:** If your log shows `Unsupported class file major version 69` in `groovy/post/classes/Common.groovy`, GroovyScript's bundled ASM does not yet support Java 25 classfiles—meaning Nomi-CEu's `postInit` scripts did not run. Run Cleanroom on **Java 21** (or update GroovyScript/Fugue) before generating your caches so cached data reflects actual Nomi-CEu recipes.
2. **Disable Forge Debug Logging:** Turn off Forge debug logging (`== Forge Debug Logging is ENABLED ==` significantly slows disk I/O).
3. **Disable VintageFix Background Item Baking (Recommended on Mobile):** In `config/vintagefix.cfg`, disable background item pre-baking so items bake lazily on demand without saturating mobile CPU cores during startup.
4. **AppCDS (Zero-Code Bonus — 10–20s off JVM Classloading):** Because your modlist is static, generate an OpenJDK Application Class-Data Sharing archive once:
   - First launch: `-XX:ArchiveClassesAtExit=nomi.jsa`
   - Subsequent launches: `-XX:SharedArchiveFile=nomi.jsa`

## Building via GitHub Actions

Push this repository to GitHub. `.github/workflows/build.yml` automatically:
1. Compiles and unit-tests the C++17 native engine across `android-aarch64` (NDK), `linux-x86_64`, `linux-aarch64`, `windows-x86_64`, and `macos-aarch64`.
2. Bundles all compiled native libraries into `META-INF/natives/` and builds the universal Cleanroom/Forge 1.12.2 JAR via RetroFuturaGradle.
3. Uploads `nomiturbo-*.jar` as a workflow artifact (and publishes a GitHub Release on `v*` tag pushes).

## Configuration (`config/nomiturbo.properties`)

Every optimization and cache is independently toggleable. `assumeStaticModlist = true` is enabled by default so NomiTurbo trusts existing caches in `config/nomiturbo/cache/` until you either delete that folder or set `rebuildCache = true` (which auto-resets to `false` after rebuilding).

## Planned for v2

- Pre-stitched `4096x4096` texture atlas binary cache + UV table upload
- Lazy on-demand HEI recipe category hydration with LRU eviction
- GregTech `RecipeMap` binary serialization cache

## License

MIT License — see [LICENSE](LICENSE).
