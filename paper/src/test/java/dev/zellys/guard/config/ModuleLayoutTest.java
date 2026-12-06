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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.common.boot.ModuleGroups;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModuleLayoutTest {
    @TempDir
    Path dir;

    private void flat() throws IOException {
        for (String module : ModuleGroups.orderedIds()) {
            Path file = dir.resolve("modules").resolve(module).resolve("config.yml");
            Files.createDirectories(file.getParent());
            Files.writeString(file, "enabled: true\n# " + module + "\n");
        }
        Files.createDirectories(dir.resolve("data"));
        Files.writeString(dir.resolve("data/graves.yml"), "a: 1\n");
        Files.writeString(dir.resolve("data/antixray.txt"), "x\n");
        Files.writeString(dir.resolve("data/guard.db"), "db");
    }

    @Test
    void everyModuleHasAGroupFolder() {
        assertEquals("modules/land/regions/config.yml", ModuleLayout.configPath("regions"));
        assertEquals("modules/combat-pvp/combat/config.yml", ModuleLayout.configPath("combat"));
        assertEquals("modules/admin/database/config.yml", ModuleLayout.configPath("database"));
        for (String module : ModuleGroups.orderedIds()) {
            assertFalse(ModuleGroups.of(module).key().equals(module), "group folder must not collide with module " + module);
        }
    }

    @Test
    void migratesAfterABackupAndKeepsTheSharedDatabase() throws IOException {
        flat();
        List<String> info = new ArrayList<>();
        List<String> warn = new ArrayList<>();
        Path backup = ModuleLayout.migrate(dir, info::add, warn::add);
        assertNotNull(backup);
        assertTrue(backup.getFileName().toString().endsWith("_pre-module-groups"));
        assertTrue(warn.isEmpty(), warn.toString());
        for (String module : ModuleGroups.orderedIds()) {
            assertTrue(Files.isRegularFile(dir.resolve(ModuleLayout.configPath(module))), module);
            assertFalse(Files.exists(dir.resolve("modules").resolve(module)), "old folder gone: " + module);
            assertTrue(Files.isRegularFile(backup.resolve("modules").resolve(module).resolve("config.yml")), "backed up: " + module);
        }
        assertTrue(Files.isRegularFile(dir.resolve("data/land/graves/graves.yml")));
        assertTrue(Files.isRegularFile(dir.resolve("data/world/antixray/antixray.txt")));
        assertTrue(Files.isRegularFile(dir.resolve("data/guard.db")));
        assertTrue(Files.isRegularFile(backup.resolve("data/graves.yml")));
        assertNull(ModuleLayout.migrate(dir, s -> { }, s -> { }), "second run has nothing to move");
    }

    @Test
    void neverOverwritesAnExistingTarget() throws IOException {
        flat();
        Path target = dir.resolve(ModuleLayout.configPath("regions"));
        Files.createDirectories(target.getParent());
        Files.writeString(target, "enabled: false\n# newer\n");
        List<String> warn = new ArrayList<>();
        ModuleLayout.migrate(dir, s -> { }, warn::add);
        assertEquals("enabled: false\n# newer\n", Files.readString(target));
        assertTrue(Files.isRegularFile(dir.resolve("modules/regions/config.yml")), "the old one stays");
        assertEquals(1, warn.size());
    }

    @Test
    void migratesACopyOfTheRealServerData() throws IOException {
        Path real = Path.of("D:/A-SERVER/servers/2/serverfiles/plugins/ZellysGuard");
        Assumptions.assumeTrue(Files.isDirectory(real.resolve("modules")), "no real data on this machine");
        copy(real, dir);
        // The real folder may already be grouped by a later build: only a flat copy proves the migration.
        Assumptions.assumeTrue(Files.isRegularFile(dir.resolve("modules/regions/config.yml")), "real data already grouped");
        String before = Files.readString(dir.resolve("modules/regions/config.yml"));
        Path backup = ModuleLayout.migrate(dir, s -> { }, s -> fail(s));
        assertNotNull(backup);
        assertEquals(before, Files.readString(dir.resolve(ModuleLayout.configPath("regions"))));
        assertEquals(before, Files.readString(backup.resolve("modules/regions/config.yml")));
        assertTrue(Files.isRegularFile(dir.resolve("data/guard.db")));
        assertTrue(Files.isRegularFile(dir.resolve("data/land/graves/graves.yml")));
    }

    private static void fail(String message) {
        throw new AssertionError(message);
    }

    private static void copy(Path from, Path to) throws IOException {
        try (Stream<Path> walk = Files.walk(from)) {
            for (Path p : (Iterable<Path>) walk::iterator) {
                Path d = to.resolve(from.relativize(p).toString());
                if (Files.isDirectory(p)) {
                    Files.createDirectories(d);
                } else if (!p.getFileName().toString().startsWith("guard.db-")) {
                    Files.copy(p, d);
                }
            }
        }
    }
}
