/*
 * Copyright (c) 2026 Zar
 *
 * This file is part of Zelly's Guard <https://github.com/Zaynr-Ecosystem/Zelly-s-Guard>.
 *
 * Zelly's Guard is free software: you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version. It is distributed WITHOUT ANY
 * WARRANTY. See the LICENSE file at the root of this repository.
 */
package dev.zellys.guard.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.common.config.ConfigSchema;
import dev.zellys.guard.common.translation.Translator;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class LegacyConfigMigrationTest {

    @Test
    void mergeAllCleansLegacyKeysAcrossRootAndModulesAndLogsSingleSummaryLine(@TempDir Path tempDir) throws IOException {
        Path rootConfig = tempDir.resolve("config.yml");
        Files.writeString(rootConfig, """
                config-version: 3
                language_file: "en"
                fallback_string: "Unknown translation"
                replace_translations: true
                use_dialogs: false
                dialogs: false
                gui-mode: "inventory"
                gui_mode: "inventory"
                prank_inventory: true
                prank:
                  inventory: true
                commands:
                  register-root-aliases: true
                  disabled-root-aliases:
                    - "guard"
                bedrock_forms: true
                setup_notice: true
                apply_recommended_on_start: false
                admin_tiers:
                  enabled: false
                blockprot_recommendation: true
                colorblind_default: false
                nexus:
                  follow_language: true
                  integrate_command_and_menu: true
                """);

        Path regionsConfig = tempDir.resolve("modules/land/regions/config.yml");
        Files.createDirectories(regionsConfig.getParent());
        Files.writeString(regionsConfig, """
                enabled: true
                max_per_player: 7
                gui-mode: "inventory"
                gui_mode: "dialog"
                """);

        ConfigSchema schema = new ConfigSchema();
        CoreSchema.register(schema);
        Translator translator = new Translator(tempDir.resolve("lang"), "en", "?");
        List<String> warnings = new ArrayList<>();
        ConfigFiles files = new ConfigFiles(tempDir, schema, warnings::add, translator);

        files.mergeAll();
        GuardConfig loaded = GuardConfig.load(files);

        assertTrue(loaded.useDialogs());
        assertTrue(loaded.dialogs());
        assertEquals(7, loaded.regionMaxPerPlayer());

        YamlConfiguration migratedRoot = YamlConfiguration.loadConfiguration(rootConfig.toFile());
        assertFalse(migratedRoot.contains("use_dialogs", true));
        assertFalse(migratedRoot.contains("dialogs", true));
        assertFalse(migratedRoot.contains("gui-mode", true));
        assertFalse(migratedRoot.contains("gui_mode", true));
        assertFalse(migratedRoot.contains("commands.register-root-aliases", true));
        assertFalse(migratedRoot.contains("commands.disabled-root-aliases", true));
        assertFalse(migratedRoot.contains("commands", true));
        assertFalse(migratedRoot.contains("prank_inventory", true));
        assertFalse(migratedRoot.contains("prank.inventory", true));
        assertFalse(migratedRoot.contains("prank", true));

        YamlConfiguration migratedRegions = YamlConfiguration.loadConfiguration(regionsConfig.toFile());
        assertEquals(7, migratedRegions.getInt("max_per_player"));
        assertFalse(migratedRegions.contains("gui-mode", true));
        assertFalse(migratedRegions.contains("gui_mode", true));

        List<String> legacySummaryLogs = warnings.stream()
                .filter(w -> w.toLowerCase().contains("removed legacy config"))
                .toList();
        assertEquals(1, legacySummaryLogs.size(), "Expected exactly one summary line for cleaned legacy keys, got: " + warnings);
        String summary = legacySummaryLogs.get(0);
        assertTrue(summary.contains("dialogs"));
        assertTrue(summary.contains("gui-mode"));
        assertTrue(summary.contains("commands.register-root-aliases"));

        warnings.clear();
        files.mergeAll();
        List<String> secondRunLegacyLogs = warnings.stream()
                .filter(w -> w.toLowerCase().contains("removed legacy config"))
                .toList();
        assertTrue(secondRunLegacyLogs.isEmpty(), "Second mergeAll must not re-add or re-log removed legacy keys");
    }

    @Test
    void oldConfigVersion1WithInvalidUseDialogsLoadsCleanly(@TempDir Path tempDir) throws IOException {
        Path rootConfig = tempDir.resolve("config.yml");
        Files.writeString(rootConfig, """
                config-version: 1
                language_file: "en"
                fallback_string: "Unknown translation"
                replace_translations: true
                use_dialogs: "invalid_mode"
                dialogs: false
                gui-mode: "inventory"
                bedrock_forms: true
                colorblind_default: false
                nexus:
                  follow_language: true
                """);

        ConfigSchema schema = new ConfigSchema();
        CoreSchema.register(schema);
        Translator translator = new Translator(tempDir.resolve("lang"), "en", "?");
        List<String> warnings = new ArrayList<>();
        ConfigFiles files = new ConfigFiles(tempDir, schema, warnings::add, translator);

        files.mergeAll();
        GuardConfig loaded = GuardConfig.load(files);

        assertTrue(loaded.useDialogs());
        assertTrue(loaded.dialogs());

        YamlConfiguration migratedRoot = YamlConfiguration.loadConfiguration(rootConfig.toFile());
        assertEquals(3, migratedRoot.getInt("config-version"));
        assertFalse(migratedRoot.contains("dialogs", true));
        assertFalse(migratedRoot.contains("gui-mode", true));

        long legacySummaryCount = warnings.stream()
                .filter(w -> w.toLowerCase().contains("removed legacy config"))
                .count();
        assertEquals(1L, legacySummaryCount, "Expected exactly one summary line for cleaned legacy keys, got: " + warnings);
    }
}
