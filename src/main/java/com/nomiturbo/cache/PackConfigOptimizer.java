package com.nomiturbo.cache;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Optimizes companion mod configs before those mods initialize:
 * 1. HEI/JEI (config/jei/jei.cfg): disables unused search trees (tooltip, color,
 *    creativeTab, resourceId) to save ~100-200 MB RAM and speed up HEI indexing while
 *    keeping item-name, @mod, and $oredict search intact.
 * 2. VintageFix (config/vintagefix.properties): enables hide_model_exceptions and disables the
 *    Java 25-broken jar_discoverer_cache when autoOptimizeVintageFixConfig=true.
 * 3. JourneyMap (journeymap/config/<ver>/journeymap.core.config): disables checkUpdates and
 *    announceMod so JourneyMap doesn't stall on offline Android devices.
 */
public final class PackConfigOptimizer {

    private PackConfigOptimizer() {}

    public static void applyIfEnabled() {
        if (NomiTurboConfig.heiSkipTooltipTree || NomiTurboConfig.heiMinimalSearchTrees) {
            patchHeiConfig(new File("config/jei/jei.cfg"));
            patchHeiConfig(new File("config/hei/hei.cfg"));
        }
        if (NomiTurboConfig.autoOptimizeVintageFixConfig) {
            patchVintageFixConfig(new File("config/vintagefix.properties"));
        }
        if (NomiTurboConfig.optimizeJourneyMapConfig) {
            patchJourneyMapConfigs(new File("journeymap/config"));
        }
    }

    private static void patchHeiConfig(File cfg) {
        if (!cfg.exists() || !cfg.isFile()) return;
        try {
            List<String> lines = Files.readAllLines(cfg.toPath(), StandardCharsets.UTF_8);
            boolean changed = false;
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                String trimmed = line.trim();
                boolean disableThis = false;
                if (NomiTurboConfig.heiSkipTooltipTree && trimmed.startsWith("S:tooltipSearchMode=")) {
                    disableThis = !trimmed.equalsIgnoreCase("S:tooltipSearchMode=DISABLED");
                } else if (NomiTurboConfig.heiMinimalSearchTrees && (
                    trimmed.startsWith("S:colorSearchMode=")
                    || trimmed.startsWith("S:creativeTabSearchMode=")
                    || trimmed.startsWith("S:resourceIdSearchMode=")
                )) {
                    disableThis = !trimmed.toUpperCase().endsWith("=DISABLED");
                }
                if (disableThis) {
                    int eq = line.indexOf('=');
                    lines.set(i, line.substring(0, eq + 1) + "DISABLED");
                    changed = true;
                }
            }
            if (changed) {
                Files.write(cfg.toPath(), lines, StandardCharsets.UTF_8);
                NomiTurboStats.hit("HEIConfigSearchTreesTrimmed");
            }
        } catch (Throwable ignored) {
        }
    }

    private static void patchVintageFixConfig(File cfg) {
        try {
            File parent = cfg.getParentFile();
            if (parent != null && !parent.exists()) {
                //noinspection ResultOfMethodCallIgnored
                parent.mkdirs();
            }

            List<String> lines = cfg.exists() && cfg.isFile()
                ? new ArrayList<>(Files.readAllLines(cfg.toPath(), StandardCharsets.UTF_8))
                : new ArrayList<>();

            Map<String, String> desired = new LinkedHashMap<>();
            desired.put("mixin.dynamic_resources.hide_model_exceptions", "true");
            desired.put("mixin.jar_discoverer_cache", "false");

            boolean changed = false;
            for (Map.Entry<String, String> entry : desired.entrySet()) {
                String key = entry.getKey();
                String val = entry.getValue();
                boolean found = false;
                for (int i = 0; i < lines.size(); i++) {
                    String trimmed = lines.get(i).trim();
                    if (trimmed.startsWith(key + "=") || trimmed.startsWith("#" + key + "=")) {
                        found = true;
                        String targetLine = key + "=" + val;
                        if (!trimmed.equals(targetLine)) {
                            lines.set(i, targetLine);
                            changed = true;
                        }
                        break;
                    }
                }
                if (!found) {
                    lines.add(key + "=" + val);
                    changed = true;
                }
            }

            if (changed) {
                Files.write(cfg.toPath(), lines, StandardCharsets.UTF_8);
                NomiTurboStats.hit("VintageFixConfigOptimized");
            }
        } catch (Throwable ignored) {
        }
    }

    private static void patchJourneyMapConfigs(File jmConfigRoot) {
        if (!jmConfigRoot.isDirectory()) return;
        File[] subdirs = jmConfigRoot.listFiles();
        if (subdirs == null) return;
        for (File sub : subdirs) {
            if (!sub.isDirectory()) continue;
            File coreCfg = new File(sub, "journeymap.core.config");
            if (!coreCfg.isFile()) continue;
            try {
                String content = new String(Files.readAllBytes(coreCfg.toPath()), StandardCharsets.UTF_8);
                String updated = content
                    .replace("\"checkUpdates\": \"true\"", "\"checkUpdates\": \"false\"")
                    .replace("\"announceMod\": \"true\"", "\"announceMod\": \"false\"");
                if (!updated.equals(content)) {
                    Files.write(coreCfg.toPath(), updated.getBytes(StandardCharsets.UTF_8));
                    NomiTurboStats.hit("JourneyMapConfigOptimized");
                }
            } catch (Throwable ignored) {
            }
        }
    }
}
