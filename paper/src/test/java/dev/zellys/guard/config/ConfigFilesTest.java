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

import dev.zellys.guard.blacklist.BlacklistSchema;
import dev.zellys.guard.common.config.ConfigCheck;
import dev.zellys.guard.common.config.ConfigSchema;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.stones.StoneSchema;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigFilesTest {

    @Test
    void freshInstallWritesOnlyTheGroupedModuleFolders(@TempDir Path tempDir) throws IOException {
        ConfigSchema schema = new ConfigSchema();
        CoreSchema.register(schema);
        new ConfigFiles(tempDir, schema, s -> {}, null).mergeAll();

        assertTrue(Files.exists(tempDir.resolve("modules/admin/database/config.yml")));
        assertTrue(!Files.exists(tempDir.resolve("modules/database")), "a flat modules/<module> folder next to the grouped one raises a warning at the second boot");
    }

    @Test
    void testResolveModularDatabasePath(@TempDir Path tempDir) {
        ConfigSchema schema = new ConfigSchema();
        CoreSchema.register(schema);
        ConfigFiles files = new ConfigFiles(tempDir, schema, s -> {}, null);

        Path resolved = files.resolvePath("database.yml");
        assertEquals(tempDir.resolve("modules/admin/database/config.yml"), resolved);
    }

    @Test
    void testAutoMigrateLegacyDatabaseFile(@TempDir Path tempDir) throws IOException {
        Path legacy = tempDir.resolve("database.yml");
        Files.writeString(legacy, "storage:\n  type: mysql\n");

        ConfigSchema schema = new ConfigSchema();
        CoreSchema.register(schema);
        ConfigFiles files = new ConfigFiles(tempDir, schema, s -> {}, null);

        Path resolved = files.resolvePath("database.yml");
        assertEquals(tempDir.resolve("modules/admin/database/config.yml"), resolved);
        assertTrue(Files.exists(resolved));
        assertTrue(Files.exists(tempDir.resolve("database.yml.migrated")));
        assertTrue(Files.readString(resolved).contains("type: mysql"));
    }

    @Test
    void testUsesNewDatabaseFileWithoutReadingLegacy(@TempDir Path tempDir) throws IOException {
        Path target = tempDir.resolve("modules/admin/database/config.yml");
        Files.createDirectories(target.getParent());
        Files.writeString(target, "storage:\n  type: sqlite\n");
        Path legacy = tempDir.resolve("database.yml");
        Files.writeString(legacy, "storage:\n  type: mysql\n");

        ConfigSchema schema = new ConfigSchema();
        CoreSchema.register(schema);
        List<String> warnings = new ArrayList<>();
        ConfigFiles files = new ConfigFiles(tempDir, schema, warnings::add, null);

        assertEquals(target, files.resolvePath("database.yml"));
        assertEquals("storage:\n  type: sqlite\n", Files.readString(target));
        assertTrue(Files.exists(legacy));
        assertTrue(warnings.stream().anyMatch(w -> w.contains("database.yml") && w.contains("using")));
        assertTrue(Files.readString(target).contains("sqlite"));
    }

    @Test
    void testAutoMigrateKeepsNumberedBackupWhenMigratedExists(@TempDir Path tempDir) throws IOException {
        Path legacy = tempDir.resolve("database.yml");
        Files.writeString(legacy, "storage:\n  type: mysql\n");
        Files.writeString(tempDir.resolve("database.yml.migrated"), "old\n");

        ConfigSchema schema = new ConfigSchema();
        CoreSchema.register(schema);
        ConfigFiles files = new ConfigFiles(tempDir, schema, s -> {}, null);

        Path resolved = files.resolvePath("database.yml");
        assertTrue(Files.exists(resolved));
        assertTrue(Files.exists(tempDir.resolve("database.yml.migrated")));
        assertTrue(Files.exists(tempDir.resolve("database.yml.migrated-2")));
        assertTrue(Files.readString(tempDir.resolve("database.yml.migrated-2")).contains("mysql"));
    }

    @Test
    void testFailedMigrationKeepsLegacyFile(@TempDir Path tempDir) throws IOException {
        Path legacy = tempDir.resolve("database.yml");
        Files.writeString(legacy, "storage:\n  type: mysql\n");
        Files.createFile(tempDir.resolve("modules"));

        ConfigSchema schema = new ConfigSchema();
        CoreSchema.register(schema);
        List<String> warnings = new ArrayList<>();
        ConfigFiles files = new ConfigFiles(tempDir, schema, warnings::add, null);

        assertEquals(legacy, files.resolvePath("database.yml"));
        assertTrue(Files.exists(legacy));
        assertTrue(warnings.stream().anyMatch(w -> w.contains("Could not migrate")));
    }

    @Test
    void testResolveModularStonesPath(@TempDir Path tempDir) {
        ConfigSchema schema = new ConfigSchema();
        CoreSchema.register(schema);
        ConfigFiles files = new ConfigFiles(tempDir, schema, s -> {}, null);

        Path stones = files.resolvePath("stones.yml");
        assertEquals(tempDir.resolve("modules/land/stones/config.yml"), stones);
    }

    @Test
    void testGuardConfigAlwaysUsesDialogs(@TempDir Path tempDir) throws IOException {
        Path configFile = tempDir.resolve("config.yml");
        Files.writeString(configFile, """
                language_file: "en"
                fallback_string: "Unknown translation"
                replace_translations: true
                use_dialogs: false
                dialogs: false
                gui-mode: "inventory"
                bedrock_forms: true
                colorblind_default: false
                nexus:
                  follow_language: true
                modules:
                  regions: true
                """);

        ConfigSchema schema = new ConfigSchema();
        CoreSchema.register(schema);
        ConfigFiles files = new ConfigFiles(tempDir, schema, s -> {}, null);

        YamlConfiguration loaded = YamlConfiguration.loadConfiguration(configFile.toFile());
        assertTrue(files.migrateGlobalKeys(loaded));
        loaded.save(configFile.toFile());

        YamlConfiguration migrated = YamlConfiguration.loadConfiguration(configFile.toFile());
        assertFalse(migrated.contains("use_dialogs", true));

        GuardConfig disabledConfig = GuardConfig.load(files);
        assertTrue(disabledConfig.dialogs());
        assertTrue(disabledConfig.useDialogs());
        assertFalse(Files.readString(configFile).contains("gui-mode"));

        GuardConfig enabledConfig = GuardConfig.load(files);
        assertTrue(enabledConfig.dialogs());
        assertTrue(enabledConfig.useDialogs());

        YamlConfiguration shipped = new YamlConfiguration();
        try (var stream = ConfigFilesTest.class.getResourceAsStream("/config.yml")) {
            assertTrue(stream != null);
            shipped.loadFromString(new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
        } catch (org.bukkit.configuration.InvalidConfigurationException e) {
            throw new IOException(e);
        }
        assertFalse(shipped.contains("use_dialogs", true));
        assertTrue(shipped.contains("pranks_enabled", true));
        assertFalse(shipped.getBoolean("pranks_enabled"));
    }

    @Test
    void testResolveModularModulePath(@TempDir Path tempDir) {
        ConfigFiles files = configFiles(tempDir, new ArrayList<>());

        assertEquals(tempDir.resolve("modules/land/regions/config.yml"),
                files.resolvePath(ConfigFiles.moduleFile("regions")));
    }

    @Test
    void testLegacyModuleFileIsMigrated(@TempDir Path tempDir) throws IOException {
        Path legacy = tempDir.resolve("regions.yml");
        Files.writeString(legacy, "max_per_player: 9\n");
        ConfigFiles files = configFiles(tempDir, new ArrayList<>());

        Path resolved = files.resolvePath(ConfigFiles.moduleFile("regions"));

        assertEquals(tempDir.resolve("modules/land/regions/config.yml"), resolved);
        assertEquals("max_per_player: 9\n", Files.readString(resolved));
        assertFalse(Files.exists(legacy));
        assertTrue(Files.exists(tempDir.resolve("regions.yml.migrated")));
    }

    @Test
    void testModuleFileWinsOverLegacyFile(@TempDir Path tempDir) throws IOException {
        Path target = tempDir.resolve("modules/land/regions/config.yml");
        Files.createDirectories(target.getParent());
        Files.writeString(target, "max_per_player: 9\n");
        Path legacy = tempDir.resolve("regions.yml");
        Files.writeString(legacy, "max_per_player: 2\n");
        List<String> warnings = new ArrayList<>();
        ConfigFiles files = configFiles(tempDir, warnings);

        assertEquals(target, files.resolvePath(ConfigFiles.moduleFile("regions")));
        assertEquals("max_per_player: 9\n", Files.readString(target));
        assertTrue(Files.exists(legacy));
        assertTrue(warnings.stream().anyMatch(w -> w.contains("regions.yml") && w.contains("using")));
    }

    @Test
    void testFailedModuleCopyKeepsLegacyFile(@TempDir Path tempDir) throws IOException {
        Path legacy = tempDir.resolve("regions.yml");
        Files.writeString(legacy, "max_per_player: 9\n");
        Files.createFile(tempDir.resolve("modules"));
        List<String> warnings = new ArrayList<>();
        ConfigFiles files = configFiles(tempDir, warnings);

        assertEquals(legacy, files.resolvePath(ConfigFiles.moduleFile("regions")));
        assertTrue(Files.exists(legacy));
        assertTrue(warnings.stream().anyMatch(w -> w.contains("Could not migrate")));
    }

    @Test
    void testOccupiedModuleTargetKeepsLegacyFile(@TempDir Path tempDir) throws IOException {
        Path legacy = tempDir.resolve("regions.yml");
        Files.writeString(legacy, "max_per_player: 9\n");
        Path target = tempDir.resolve("modules/land/regions/config.yml");
        Files.createDirectories(target);
        List<String> warnings = new ArrayList<>();
        ConfigFiles files = configFiles(tempDir, warnings);

        assertEquals(legacy, files.resolvePath(ConfigFiles.moduleFile("regions")));
        assertTrue(Files.exists(legacy));
        assertTrue(warnings.stream().anyMatch(w -> w.contains("Could not migrate")));
    }

    @Test
    void testEmbeddedRootSectionIsMigrated(@TempDir Path tempDir) throws IOException {
        Path root = tempDir.resolve("config.yml");
        Files.writeString(root, """
                config-version: 3
                language_file: "en"
                modules:
                  regions: true
                regions:
                  max_per_player: 7
                  min_size: 5
                """);
        List<String> warnings = new ArrayList<>();
        ConfigFiles files = configFiles(tempDir, warnings);

        files.migrateRootSections();

        Path target = tempDir.resolve("modules/land/regions/config.yml");
        YamlConfiguration module = YamlConfiguration.loadConfiguration(target.toFile());
        assertEquals(7, module.getInt("max_per_player"));
        assertEquals(5, module.getInt("min_size"));
        assertTrue(module.getBoolean("enabled"));
        YamlConfiguration live = YamlConfiguration.loadConfiguration(root.toFile());
        assertEquals(3, live.getInt("config-version"));
        assertEquals("en", live.getString("language_file"));
        assertFalse(live.contains("regions"));
        assertFalse(live.contains("modules"));
        Path archive = tempDir.resolve("config.yml.migrated-1");
        assertTrue(Files.exists(archive));
        assertTrue(Files.readString(archive).contains("regions:"));
        assertTrue(warnings.stream().anyMatch(w -> w.contains("Migrated the regions section")));
        assertTrue(warnings.stream().anyMatch(w -> w.contains("Archived the previous config.yml")));
    }

    @Test
    void testEmbeddedMigrationKeepsExistingModuleKeys(@TempDir Path tempDir) throws IOException {
        Path target = tempDir.resolve("modules/land/regions/config.yml");
        Files.createDirectories(target.getParent());
        Files.writeString(target, "enabled: false\nmax_per_player: 9\n");
        Path root = tempDir.resolve("config.yml");
        Files.writeString(root, """
                config-version: 3
                modules:
                  regions: true
                regions:
                  max_per_player: 7
                  min_size: 5
                """);
        ConfigFiles files = configFiles(tempDir, new ArrayList<>());

        files.migrateRootSections();

        YamlConfiguration module = YamlConfiguration.loadConfiguration(target.toFile());
        assertFalse(module.getBoolean("enabled"));
        assertEquals(9, module.getInt("max_per_player"));
        assertEquals(5, module.getInt("min_size"));
        assertTrue(Files.exists(tempDir.resolve("config.yml.migrated-1")));
    }

    @Test
    void testEmbeddedMigrationUsesNextArchiveNumber(@TempDir Path tempDir) throws IOException {
        Files.writeString(tempDir.resolve("config.yml.migrated-1"), "old\n");
        Path root = tempDir.resolve("config.yml");
        Files.writeString(root, """
                config-version: 3
                modules:
                  debug: true
                """);
        ConfigFiles files = configFiles(tempDir, new ArrayList<>());

        files.migrateRootSections();

        assertTrue(Files.exists(tempDir.resolve("config.yml.migrated-2")));
        assertTrue(Files.readString(tempDir.resolve("config.yml.migrated-2")).contains("debug: true"));
    }

    @Test
    void testEmbeddedRootToggleMergesIntoLegacyModuleFile(@TempDir Path tempDir) throws IOException {
        Path legacy = tempDir.resolve("stones.yml");
        Files.writeString(legacy, "stone_block: DIAMOND_ORE\n");
        Path root = tempDir.resolve("config.yml");
        Files.writeString(root, """
                config-version: 3
                modules:
                  stones: true
                """);
        ConfigFiles files = configFiles(tempDir, new ArrayList<>());

        files.migrateRootSections();

        Path target = tempDir.resolve("modules/land/stones/config.yml");
        YamlConfiguration module = YamlConfiguration.loadConfiguration(target.toFile());
        assertTrue(module.getBoolean("enabled"));
        assertEquals("DIAMOND_ORE", module.getString("stone_block"));
        assertTrue(Files.exists(tempDir.resolve("stones.yml.migrated")));
        assertFalse(Files.exists(legacy));
        assertFalse(YamlConfiguration.loadConfiguration(root.toFile()).contains("modules"));
    }

    @Test
    void testModuleEnableComesFromModuleFile(@TempDir Path tempDir) throws IOException {
        Path target = tempDir.resolve("modules/land/regions/config.yml");
        Files.createDirectories(target.getParent());
        Files.writeString(target, "enabled: true\nmax_per_player: 11\n");
        Files.writeString(tempDir.resolve("config.yml"), """
                config-version: 3
                modules:
                  regions: false
                """);
        ConfigFiles files = configFiles(tempDir, new ArrayList<>());

        GuardConfig config = GuardConfig.load(files);

        assertTrue(config.module("regions"));
        assertEquals(11, config.regionMaxPerPlayer());
    }

    @Test
    void testLegacyRootToggleIsNotReadAfterMigration(@TempDir Path tempDir) throws IOException {
        Path target = tempDir.resolve("modules/land/regions/config.yml");
        Files.createDirectories(target.getParent());
        Files.writeString(target, "enabled: false\n");
        Files.writeString(tempDir.resolve("config.yml"), """
                config-version: 3
                modules:
                  regions: true
                """);
        ConfigFiles files = configFiles(tempDir, new ArrayList<>());

        GuardConfig config = GuardConfig.load(files);

        assertFalse(config.module("regions"));
    }

    @Test
    void cleanBootLogsNoMissingKeysWarningForAllShippedConfigs(@TempDir Path tempDir) {
        ConfigSchema schema = new ConfigSchema();
        CoreSchema.register(schema);
        StoneSchema.register(schema);
        BlacklistSchema.register(schema);

        Logger logger = Logger.getLogger("CleanBootConfigTest-" + System.nanoTime());
        logger.setUseParentHandlers(false);
        List<LogRecord> records = new ArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                if (record != null) {
                    records.add(record);
                }
            }

            @Override
            public void flush() {}

            @Override
            public void close() {}
        };
        logger.addHandler(handler);

        Translator translator = new Translator(tempDir.resolve("lang"), "en", "?");
        ConfigFiles files = new ConfigFiles(tempDir, schema, logger::warning, translator);
        files.mergeAll();

        assertEquals(14, ConfigFiles.MODULES.size());
        List<String> configPaths = new ArrayList<>();
        configPaths.add("config.yml");
        for (String module : ConfigFiles.MODULES) {
            configPaths.add(ConfigFiles.moduleFile(module));
        }

        for (String file : configPaths) {
            Path resolved = files.resolvePath(file);
            assertTrue(Files.isRegularFile(resolved), "Expected shipped config at " + resolved);
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(resolved.toFile());
            assertTrue(ConfigCheck.missing(schema.forFile(file), yaml.getValues(true)).isEmpty(),
                    () -> "Missing schema keys in " + file + ": " + ConfigCheck.missing(schema.forFile(file), yaml.getValues(true)));
        }

        List<String> addedWarnings = records.stream()
                .filter(r -> r.getLevel().intValue() >= Level.WARNING.intValue())
                .map(LogRecord::getMessage)
                .filter(msg -> msg != null && msg.contains("Added "))
                .toList();
        assertTrue(addedWarnings.isEmpty(), "Unexpected missing-key warnings on clean boot: " + addedWarnings);
    }

    private static ConfigFiles configFiles(Path dataFolder, List<String> warnings) {
        ConfigSchema schema = new ConfigSchema();
        CoreSchema.register(schema);
        return new ConfigFiles(dataFolder, schema, warnings::add, null);
    }
}
