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

import java.io.File;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RecommendedServiceTest {

    @TempDir
    Path tempDir;

    private Plugin plugin;

    @BeforeEach
    void setup() throws Exception {
        plugin = (Plugin) Proxy.newProxyInstance(
                Plugin.class.getClassLoader(),
                new Class<?>[]{Plugin.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getDataFolder" -> tempDir.toFile();
                    case "getLogger" -> Logger.getLogger("GuardTest");
                    case "getName" -> "ZellysGuard";
                    default -> defaultValue(method.getReturnType());
                });

        YamlConfiguration root = new YamlConfiguration();
        root.set("language", "en");
        root.save(tempDir.resolve("config.yml").toFile());

        for (String mod : RecommendedService.MODULE_IDS) {
            Path modDir = dev.zellys.guard.config.ModuleLayout.moduleDir(tempDir, mod);
            Files.createDirectories(modDir);
            YamlConfiguration modConf = new YamlConfiguration();
            modConf.set("enabled", false);
            modConf.save(modDir.resolve("config.yml").toFile());
        }
    }

    @Test
    void testRecommendedModulesListExcludesStubsAndIncludesIntegrations() {
        assertTrue(RecommendedService.RECOMMENDED_MODULES.contains("integrations"));
        assertFalse(RecommendedService.RECOMMENDED_MODULES.contains("blacklist"));
        assertFalse(RecommendedService.RECOMMENDED_MODULES.contains("antixray"));
    }

    @Test
    void recommendedTurnsWorldsOnAndUndoTurnsItOff() {
        Path worlds = tempDir.resolve("modules/world/worlds/config.yml");
        assertEquals(RecommendedService.Result.APPLIED, RecommendedService.apply(plugin, "all", false));
        assertTrue(YamlConfiguration.loadConfiguration(worlds.toFile()).getBoolean("enabled"));
        assertEquals(RecommendedService.Result.UNDONE, RecommendedService.undo(plugin, "all"));
        assertFalse(YamlConfiguration.loadConfiguration(worlds.toFile()).getBoolean("enabled"));
    }

    @Test
    void testApplyAllApplyTwiceForceAndUndo() throws Exception {
        assertEquals(RecommendedService.Result.APPLIED, RecommendedService.apply(plugin, "all", false));

        YamlConfiguration root = YamlConfiguration.loadConfiguration(tempDir.resolve("config.yml").toFile());
        assertTrue(root.getBoolean(RecommendedService.marker("config")));

        Path claimFile = tempDir.resolve("modules/land/claims/config.yml");
        YamlConfiguration claimConf = YamlConfiguration.loadConfiguration(claimFile.toFile());
        assertTrue(claimConf.getBoolean("enabled"));

        assertEquals(RecommendedService.Result.ALREADY, RecommendedService.apply(plugin, "all", false));

        assertEquals(RecommendedService.Result.APPLIED, RecommendedService.apply(plugin, "all", true));

        assertEquals(RecommendedService.Result.UNDONE, RecommendedService.undo(plugin, "all"));

        claimConf = YamlConfiguration.loadConfiguration(claimFile.toFile());
        assertFalse(claimConf.getBoolean("enabled"));

        assertEquals(RecommendedService.Result.NOTHING_TO_UNDO, RecommendedService.undo(plugin, "all"));
    }

    @Test
    void testApplyAndUndoSingleModule() throws Exception {
        assertEquals(RecommendedService.Result.APPLIED, RecommendedService.apply(plugin, "claims", false));

        Path claimFile = tempDir.resolve("modules/land/claims/config.yml");
        YamlConfiguration claimConf = YamlConfiguration.loadConfiguration(claimFile.toFile());
        assertTrue(claimConf.getBoolean("enabled"));

        assertEquals(RecommendedService.Result.ALREADY, RecommendedService.apply(plugin, "claims", false));
        assertEquals(RecommendedService.Result.APPLIED, RecommendedService.apply(plugin, "claims", true));

        assertEquals(RecommendedService.Result.UNDONE, RecommendedService.undo(plugin, "claims"));
        claimConf = YamlConfiguration.loadConfiguration(claimFile.toFile());
        assertFalse(claimConf.getBoolean("enabled"));

        assertEquals(RecommendedService.Result.NOTHING_TO_UNDO, RecommendedService.undo(plugin, "claims"));
    }

    @Test
    void testApplyAndUndoConfig() {
        assertEquals(RecommendedService.Result.APPLIED, RecommendedService.apply(plugin, "config", false));
        assertEquals(RecommendedService.Result.ALREADY, RecommendedService.apply(plugin, "config", false));
        assertEquals(RecommendedService.Result.APPLIED, RecommendedService.apply(plugin, "config", true));
        assertEquals(RecommendedService.Result.UNDONE, RecommendedService.undo(plugin, "config"));
        assertEquals(RecommendedService.Result.NOTHING_TO_UNDO, RecommendedService.undo(plugin, "config"));
    }

    @Test
    void testApplyAndUndoModules() throws Exception {
        assertEquals(RecommendedService.Result.APPLIED, RecommendedService.apply(plugin, "modules", false));

        for (String mod : RecommendedService.RECOMMENDED_MODULES) {
            Path modFile = tempDir.resolve(dev.zellys.guard.config.ModuleLayout.configPath(mod));
            assertTrue(YamlConfiguration.loadConfiguration(modFile.toFile()).getBoolean("enabled"), mod);
        }
        assertFalse(YamlConfiguration.loadConfiguration(tempDir.resolve("modules/world/blacklist/config.yml").toFile()).getBoolean("enabled"));
        assertFalse(YamlConfiguration.loadConfiguration(tempDir.resolve("modules/world/antixray/config.yml").toFile()).getBoolean("enabled"));

        assertEquals(RecommendedService.Result.ALREADY, RecommendedService.apply(plugin, "modules", false));
        assertEquals(RecommendedService.Result.APPLIED, RecommendedService.apply(plugin, "modules", true));

        assertEquals(RecommendedService.Result.UNDONE, RecommendedService.undo(plugin, "modules"));

        for (String mod : RecommendedService.RECOMMENDED_MODULES) {
            Path modFile = tempDir.resolve(dev.zellys.guard.config.ModuleLayout.configPath(mod));
            assertFalse(YamlConfiguration.loadConfiguration(modFile.toFile()).getBoolean("enabled"), mod);
        }

        assertEquals(RecommendedService.Result.NOTHING_TO_UNDO, RecommendedService.undo(plugin, "modules"));
    }

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive() || type == void.class) {
            return null;
        }
        if (type == boolean.class) {
            return false;
        }
        if (type == int.class) {
            return 0;
        }
        return 0L;
    }
}
