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
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.common.config.ConfigSchema;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RecommendedSafetyTest {
    @TempDir
    Path folder;

    private final Plugin plugin = (Plugin) Proxy.newProxyInstance(Plugin.class.getClassLoader(), new Class<?>[] {Plugin.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "getDataFolder" -> folder.toFile();
                case "getLogger" -> Logger.getLogger("recommended");
                default -> null;
            });

    private Path write(String module, String yaml) throws IOException {
        Path file = folder.resolve(dev.zellys.guard.config.ModuleLayout.configPath(module));
        Files.createDirectories(file.getParent());
        Files.writeString(file, yaml);
        return file;
    }

    private static Object value(Path file, String key) {
        return YamlConfiguration.loadConfiguration(file.toFile()).get(key);
    }

    @Test
    void recommendedTurnsOnTheSafeValuesOfAnEnabledModuleAndUndoRestoresThem() throws IOException {
        Path claims = write("claims", """
                enabled: true
                block_locks:
                  on_abandon: unlock
                  queue_unloaded: false
                default_protection:
                  protected_blocks: false
                  build: false
                """);
        Path combat = write("combat", """
                enabled: true
                punish_disconnect: false
                punish_action: KILL
                """);

        assertEquals(RecommendedService.Result.APPLIED, RecommendedService.apply(plugin, "claims", false));
        assertEquals(RecommendedService.Result.APPLIED, RecommendedService.apply(plugin, "combat", false));

        assertEquals("keep", value(claims, "block_locks.on_abandon"));
        assertEquals(true, value(claims, "block_locks.queue_unloaded"));
        assertEquals(true, value(claims, "default_protection.protected_blocks"));
        assertEquals(false, value(claims, "default_protection.build"));
        assertEquals(true, value(combat, "punish_disconnect"));
        assertEquals("KILL", value(combat, "punish_action"));
        assertEquals(RecommendedService.Result.ALREADY, RecommendedService.apply(plugin, "claims", false));

        assertEquals(RecommendedService.Result.UNDONE, RecommendedService.undo(plugin, "claims"));
        assertEquals(RecommendedService.Result.UNDONE, RecommendedService.undo(plugin, "combat"));

        assertEquals("unlock", value(claims, "block_locks.on_abandon"));
        assertEquals(false, value(claims, "block_locks.queue_unloaded"));
        assertEquals(false, value(claims, "default_protection.protected_blocks"));
        assertEquals(false, value(combat, "punish_disconnect"));
    }

    @Test
    void everyRiskyOptionHasAMenuEntryWithASafeDefault() {
        ConfigSchema schema = new ConfigSchema();
        CoreSchema.register(schema);

        Map<String, Map<String, Object>> safe = Map.of(
                "claims", Map.of("default_protection.protected_blocks", true, "block_locks.on_abandon", "keep",
                        "block_locks.queue_unloaded", true),
                "combat", Map.of("punish_disconnect", true));

        assertEquals(safe, RecommendedService.RECOMMENDED_SAFETY);
        safe.forEach((module, values) -> values.forEach((key, value) -> {
            var entry = schema.entries().stream()
                    .filter(e -> e.file().equals(ConfigFiles.moduleFile(module)) && e.path().equals(key)).findFirst();
            assertTrue(entry.isPresent(), module + " " + key);
            assertEquals(String.valueOf(value), String.valueOf(entry.get().def()), key);
        }));
    }
}
