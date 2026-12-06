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
package dev.zellys.guard.module;

import dev.zellys.guard.blacklist.BlacklistSchema;
import dev.zellys.guard.combat.CombatManager;
import dev.zellys.guard.combat.CombatModule;
import dev.zellys.guard.common.config.ConfigSchema;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.config.ConfigFiles;
import dev.zellys.guard.region.RegionManager;
import dev.zellys.guard.stones.StoneManager;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModuleReloadLifecycleTest {
    private static Player fakePlayer(UUID id) {
        return (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[] { Player.class },
                (proxy, method, args) -> "getUniqueId".equals(method.getName()) ? id : null
        );
    }

    @Test
    void moduleRegistryIsolatesFailingReloadAndSyncsHealthyModules(@TempDir Path tempDir) {
        Translator translator = new Translator(tempDir.resolve("lang"), "en", "?");
        List<String> warnings = new ArrayList<>();
        ModuleRegistry registry = new ModuleRegistry(warnings::add, translator);
        AtomicBoolean healthyReloaded = new AtomicBoolean(false);

        GuardModule failing = new GuardModule() {
            @Override
            public String id() {
                return "failing";
            }

            @Override
            public void enable() {
            }

            @Override
            public void disable() {
            }

            @Override
            public void reload() {
                throw new IllegalStateException("boom");
            }
        };

        GuardModule healthy = new GuardModule() {
            @Override
            public String id() {
                return "healthy";
            }

            @Override
            public void enable() {
            }

            @Override
            public void disable() {
            }

            @Override
            public void reload() {
                healthyReloaded.set(true);
            }
        };

        registry.add(failing, true);
        registry.add(healthy, true);
        registry.enableAll();

        registry.reloadAll();
        assertTrue(healthyReloaded.get());
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("failing"));

        healthyReloaded.set(false);
        warnings.clear();
        registry.syncWantedModules(Map.of("failing", true, "healthy", true));
        assertTrue(healthyReloaded.get());
        assertEquals(1, warnings.size());
    }

    @Test
    void combatModuleReloadPrunesExpiredTags() {
        CombatModule module = new CombatModule(null);
        CombatManager manager = module.manager();
        Player activePlayer = fakePlayer(UUID.randomUUID());
        Player expiredPlayer = fakePlayer(UUID.randomUUID());

        manager.tag(activePlayer, 30);
        manager.tag(expiredPlayer, 1);

        try {
            var field = CombatManager.class.getDeclaredField("tagged");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            Map<UUID, Long> taggedMap = (Map<UUID, Long>) field.get(manager);
            taggedMap.put(expiredPlayer.getUniqueId(), System.currentTimeMillis() - 5000L);
            module.reload();
            assertTrue(manager.isTagged(activePlayer));
            assertFalse(manager.isTagged(expiredPlayer));
            assertEquals(1, taggedMap.size());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void stoneManagerReloadUpdatesConfiguredLimitsAndBlock() throws Exception {
        RegionManager regions = new RegionManager();
        StoneManager manager = new StoneManager(regions, null,
                dev.zellys.guard.stones.StoneSettings.load(Map.of("max_per_player", 2), null, m -> true, id -> {}));
        assertEquals(2, manager.maxPerPlayer());

        org.bukkit.configuration.file.YamlConfiguration yaml = new org.bukkit.configuration.file.YamlConfiguration();
        yaml.loadFromString("tiers:\n  small: {material: COAL_ORE, radius: [12, 16, 14]}\n");
        manager.apply(dev.zellys.guard.stones.StoneSettings.load(Map.of("max_per_player", 8),
                yaml.getConfigurationSection("tiers"), m -> true, id -> {}));
        assertEquals(8, manager.maxPerPlayer());
        assertEquals(16, manager.tiers().get("small").radiusY());
    }

    @Test
    void blacklistSchemaRegistersAndReloadsFromConfigFiles(@TempDir Path tempDir) throws Exception {
        ConfigSchema schema = new ConfigSchema();
        BlacklistSchema.register(schema);
        assertTrue(schema.find(BlacklistSchema.FILE, "notify_admins").isPresent());
        assertTrue(schema.find(BlacklistSchema.FILE, "denied_blocks").isPresent());

        Translator translator = new Translator(tempDir.resolve("lang"), "en", "?");
        Path blacklistFile = tempDir.resolve(BlacklistSchema.FILE);
        Files.createDirectories(blacklistFile.getParent());
        Files.writeString(blacklistFile, """
                enabled: true
                notify_admins: false
                denied_blocks:
                  - TNT
                  - BEDROCK
                """);
        ConfigFiles files = new ConfigFiles(tempDir, schema, msg -> {}, translator);

        BlacklistSchema loaded = new BlacklistSchema();
        loaded.reload(files.values(BlacklistSchema.FILE));
        assertFalse(loaded.notifyAdmins);
        assertEquals(List.of("TNT", "BEDROCK"), loaded.deniedBlocks);

        Files.writeString(blacklistFile, """
                enabled: true
                notify_admins: true
                denied_blocks: []
                """);
        loaded.reload(files.values(BlacklistSchema.FILE));
        assertTrue(loaded.notifyAdmins);
        assertEquals(List.of(), loaded.deniedBlocks);
    }
}
