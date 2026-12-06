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

package dev.zellys.guard.stones;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.common.translation.TranslationKey;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class StoneMigrationTest {
    private static final String LEGACY = """
            enabled: true
            stone_block: "COAL_ORE"
            radius_x: 7
            radius_y: 8
            radius_z: 9
            max_per_player: 3
            tiers:
              - "IRON_ORE:20:20:20"
              - "BROKEN:1"
              - "DIAMOND_ORE:40:40:40"
              - "COAL_ORE:11:12:13"
            """;

    @TempDir
    Path tempDir;

    private Path legacy() throws IOException {
        return Files.writeString(tempDir.resolve("config.yml"), LEGACY);
    }

    @Test
    void backsUpThenConvertsOnce() throws Exception {
        Path config = legacy();
        List<String> seenAtBackup = new ArrayList<>();
        StoneMigration.Result result = StoneMigration.run(config, tempDir.resolve("backups"),
                folder -> seenAtBackup.add(Files.readString(config)));
        assertNotNull(result);
        assertEquals(3, result.tiers());
        assertEquals(List.of(LEGACY), seenAtBackup);
        assertEquals(LEGACY, Files.readString(result.backup().resolve("stones-config.yml")));
        assertTrue(result.backup().getFileName().toString().startsWith("pre-stones_"));

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(config.toFile());
        StoneSettings settings = StoneSettings.load(
                Map.of("require_tag", yaml.getBoolean("require_tag"), "max_per_player", yaml.getInt("max_per_player")),
                yaml.getConfigurationSection("tiers"), material -> true, id -> {
                    throw new AssertionError(id);
                });
        assertEquals(List.of("small", "iron_ore", "diamond_ore"), List.copyOf(settings.tiers().keySet()));
        StoneTier small = settings.tiers().get("small");
        assertEquals(Material.COAL_ORE, small.material());
        assertEquals(12, small.radiusY());
        assertEquals(20, settings.tiers().get("iron_ore").radiusX());
        assertTrue(settings.requireTag());
        assertEquals(3, settings.maxPerPlayer());
        assertEquals(2, yaml.getInt("config_version"));
        assertFalse(yaml.contains("stone_block"));
        assertFalse(yaml.contains("radius_x"));

        assertNull(StoneMigration.run(config, tempDir.resolve("backups"), folder -> {
            throw new AssertionError("migrated twice");
        }));
    }

    @Test
    void aFailedBackupLeavesTheFileUntouched() throws Exception {
        Path config = legacy();
        assertThrows(IOException.class, () -> StoneMigration.run(config, tempDir.resolve("backups"), folder -> {
            throw new IOException("disk full");
        }));
        assertEquals(LEGACY, Files.readString(config));
    }

    @Test
    void theShippedDefaultNeedsNoMigrationAndLoadsThreeStones() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        try (var in = getClass().getResourceAsStream("/modules/stones/config.yml")) {
            yaml.load(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
        }
        assertFalse(StoneMigration.needed(yaml));
        StoneSettings settings = StoneSettings.load(Map.of(), yaml.getConfigurationSection("tiers"),
                material -> true, id -> {
                    throw new AssertionError(id);
                });
        assertEquals(List.of("small", "medium", "large"), List.copyOf(settings.tiers().keySet()));
    }

    @Test
    void editsAreValidatedBeforeTheyAreSaved() throws Exception {
        Path config = Files.writeString(tempDir.resolve("config.yml"), StoneTierTest.TWO_TIERS);
        assertNull(StoneConfig.set(config, "gold", "material", "gold_ore", material -> true));
        assertNull(StoneConfig.set(config, "gold", "radius_y", "300", material -> true));
        assertNull(StoneConfig.set(config, "gold", "lore", "one|two", material -> true));
        assertEquals(TranslationKey.STONE_EDIT_DUPLICATE,
                StoneConfig.set(config, "gold", "material", "COAL_ORE", material -> true));
        assertEquals(TranslationKey.STONE_EDIT_INVALID,
                StoneConfig.set(config, "gold", "radius_x", "300", material -> true));
        assertEquals(TranslationKey.STONE_EDIT_INVALID,
                StoneConfig.set(config, "gold", "price", "NaN", material -> true));
        assertEquals(TranslationKey.STONE_EDIT_BAD_ID,
                StoneConfig.set(config, "Bad.Id", "material", "STONE", material -> true));
        assertEquals(TranslationKey.STONE_UNKNOWN_NAME,
                StoneConfig.set(config, "ghost", "price", "1", material -> true));

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(config.toFile());
        assertEquals("GOLD_ORE", yaml.getString("tiers.gold.material"));
        assertEquals(List.of(10, 300, 10), yaml.getList("tiers.gold.radius"));
        assertEquals(List.of("one", "two"), yaml.getStringList("tiers.gold.lore"));
        assertTrue(StoneConfig.delete(config, "gold"));
        assertFalse(StoneConfig.delete(config, "gold"));
    }
}
