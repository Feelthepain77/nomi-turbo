package com.nomiturbo.cache;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

/**
 * Patches HEI/JEI's config/jei/jei.cfg before HEI initializes when heiSkipTooltipTree=true.
 * Setting S:tooltipSearchMode=DISABLED uses HEI's native fast-path to completely skip the
 * 30s+ blocking [tooltip] search tree build across all HEI 4.x versions without Mixin fragility.
 */
public final class HEIConfigPatcher {

    private HEIConfigPatcher() {}

    public static void applyIfEnabled() {
        if (!NomiTurboConfig.heiSkipTooltipTree) return;

        patchFile(new File("config/jei/jei.cfg"));
        patchFile(new File("config/hei/hei.cfg"));
    }

    private static void patchFile(File cfg) {
        if (!cfg.exists() || !cfg.isFile()) return;
        try {
            List<String> lines = Files.readAllLines(cfg.toPath(), StandardCharsets.UTF_8);
            boolean changed = false;
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                String trimmed = line.trim();
                if (trimmed.startsWith("S:tooltipSearchMode=") && !trimmed.equalsIgnoreCase("S:tooltipSearchMode=DISABLED")) {
                    int eq = line.indexOf('=');
                    lines.set(i, line.substring(0, eq + 1) + "DISABLED");
                    changed = true;
                }
            }
            if (changed) {
                Files.write(cfg.toPath(), lines, StandardCharsets.UTF_8);
                NomiTurboStats.hit("HEIConfigTooltipDisabled");
            }
        } catch (Throwable ignored) {
        }
    }
}
