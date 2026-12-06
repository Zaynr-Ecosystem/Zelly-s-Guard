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
package dev.zellys.guard.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.common.world.WorldProfile;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorldProfileServiceTest {

    @TempDir
    Path tempDir;

    private WorldProfileService service;

    @BeforeEach
    void setUp() throws Exception {
        Path modulesWorlds = dev.zellys.guard.config.ModuleLayout.moduleDir(tempDir, "worlds");
        Files.createDirectories(modulesWorlds);

        YamlConfiguration config = new YamlConfiguration();
        config.set("enabled", true);

        config.set("worlds.pvp.enabled", true);
        config.set("worlds.pvp.world", "world_pvp");
        config.set("worlds.pvp.alias", "PvP");
        config.set("worlds.pvp.pvp", true);
        config.set("worlds.pvp.allow-pranks", true);
        config.set("worlds.pvp.keep-inventory", false);

        config.set("worlds.peaceful.enabled", true);
        config.set("worlds.peaceful.world", "world_peaceful");
        config.set("worlds.peaceful.alias", "Peaceful");
        config.set("worlds.peaceful.pvp", false);
        config.set("worlds.peaceful.allow-pranks", false);
        config.set("worlds.peaceful.keep-inventory", true);

        config.save(modulesWorlds.resolve("config.yml").toFile());

        service = new WorldProfileService(null, tempDir.toFile());
        service.load();
    }

    @Test
    void resolvesProfilesByWorldNameKeyAndAlias() {
        Optional<WorldProfile> byWorld = service.getProfile("world_pvp");
        assertTrue(byWorld.isPresent());
        assertEquals("world_pvp", byWorld.get().worldName());
        assertEquals("PvP", byWorld.get().alias());
        assertTrue(byWorld.get().pvp());

        Optional<WorldProfile> byKey = service.getProfile("peaceful");
        assertTrue(byKey.isPresent());
        assertEquals("world_peaceful", byKey.get().worldName());
        assertFalse(byKey.get().pvp());
        assertTrue(byKey.get().keepInventory());

        Optional<WorldProfile> byAlias = service.getProfile("Peaceful");
        assertTrue(byAlias.isPresent());
        assertEquals("world_peaceful", byAlias.get().worldName());
    }

    @Test
    void moduleDisabledLoadsNoProfiles() throws Exception {
        Path file = tempDir.resolve("modules/world/worlds/config.yml");
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file.toFile());
        config.set("enabled", false);
        config.save(file.toFile());
        service.reload();
        assertTrue(service.findConfiguredProfileData("world_pvp").isEmpty());
        assertFalse(service.getProfile("world_pvp").isPresent());
    }

    @Test
    void fallbackToDefaultWhenNotFound() {
        WorldProfile fallback = service.getProfileOrDefault("random_world");
        assertNotNull(fallback);
        assertEquals("random_world", fallback.worldName());
        assertEquals("", fallback.difficulty());
    }

    @Test
    void profileDataMapContainsExpectedKeys() {
        Map<String, Object> data = service.getProfileData("world_pvp");
        assertNotNull(data);
        assertEquals("world_pvp", data.get("world"));
        assertEquals("PvP", data.get("alias"));
        assertFalse(data.containsKey("chat_profile"));
        assertEquals(true, data.get("pvp"));
    }

    @Test
    void findConfiguredProfileDataReturnsEmptyForUnconfiguredWorld() {
        assertTrue(service.findConfiguredProfileData("unconfigured_world").isEmpty());
        Map<String, Object> configured = service.findConfiguredProfileData("world_pvp");
        assertEquals("world_pvp", configured.get("world"));
        assertEquals("PvP", configured.get("alias"));
    }

    public static final class DummyNexusProfileService {
        boolean cleared;
        public void clearCache() {
            cleared = true;
        }
    }

    @Test
    void nexusLinkClearsRegisteredNexusWorldProfileCache() {
        DummyNexusProfileService nexusProfileService = new DummyNexusProfileService();
        assertTrue(dev.zellys.guard.link.NexusLink.invokeClearCache(nexusProfileService, null));
        assertTrue(nexusProfileService.cleared);
    }

    @Test
    void bundledWorldsConfigUsesNeutralWorldNames() throws Exception {
        try (var stream = WorldProfileService.class.getResourceAsStream("/modules/worlds/config.yml")) {
            assertNotNull(stream);
            String yamlText = new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(yamlText.contains("world_pvp"));
            assertTrue(yamlText.contains("world_peaceful"));
            assertFalse(yamlText.toLowerCase(java.util.Locale.ROOT).contains("h" + "k4_"));
        }
    }
}
