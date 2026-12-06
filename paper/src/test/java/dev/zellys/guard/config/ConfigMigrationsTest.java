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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigMigrationsTest {
    private static final String OLD_SECTION = "blockprot";

    @TempDir
    Path root;

    private final List<String> log = new ArrayList<>();

    private Path write(String file, String yaml) throws IOException {
        Path path = root.resolve(file);
        Files.createDirectories(path.getParent());
        Files.writeString(path, yaml);
        return path;
    }

    private void migrate() {
        ConfigMigrations.run(root, root::resolve, log::add, log::add);
    }

    private static YamlConfiguration yaml(Path file) {
        return YamlConfiguration.loadConfiguration(file.toFile());
    }

    private List<Path> backups() throws IOException {
        Path folder = root.resolve("backups");
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> list = Files.list(folder)) {
            return list.toList();
        }
    }

    @Test
    void renamesThePrefixWorldKeysAndGreetingDisplayAfterABackup() throws IOException {
        String rootText = "theme:\n  prefix: '<red>[Zg]</red>'\n";
        Path core = write("config.yml", rootText);
        Path claims = write("modules/land/claims/config.yml", "greetings:\n  display: title\n  enabled: true\n");
        Path worlds = write("modules/world/worlds/config.yml",
                "worlds:\n  pvp:\n    " + OLD_SECTION + ":\n      enabled: false\n      max-locks: 7\n");

        migrate();

        assertEquals("<red>[ZG]</red>", yaml(core).getString("theme.prefix"));
        assertEquals("title", yaml(core).getString("messages.delivery.overrides.claim.greeting_message"));
        assertEquals("title", yaml(core).getString("messages.delivery.overrides.claim.farewell_message"));
        assertFalse(yaml(claims).contains("greetings.display"));
        assertEquals(true, yaml(claims).getBoolean("greetings.enabled"));
        assertFalse(yaml(worlds).contains("worlds.pvp." + OLD_SECTION));
        assertEquals(false, yaml(worlds).get("worlds.pvp.blockprot-reloaded.enabled"));
        assertFalse(yaml(worlds).contains("worlds.pvp.blockprot-reloaded.max-locks"));
        assertEquals(2, yaml(worlds).getInt("config-version"));
        assertEquals(1, backups().size());
        assertEquals(rootText, Files.readString(backups().get(0).resolve("config.yml")));
        assertEquals(true, Files.readString(backups().get(0).resolve("modules/world/worlds/config.yml")).contains(OLD_SECTION + ":"));
    }

    @Test
    void worldKeysGuardNeverAppliedAreResetAfterABackup() throws IOException {
        String old = "config-version: 1\nworlds:\n  pvp:\n    pvp: false\n    difficulty: HARD\n    economy-profile: x\n"
                + "    border:\n      size: 10000\n    blockprot-reloaded:\n      enabled: false\n      max-locks: 64\n";
        Path worlds = write("modules/world/worlds/config.yml", old);

        migrate();

        for (String gone : List.of("difficulty", "economy-profile", "border", "blockprot-reloaded.max-locks")) {
            assertFalse(yaml(worlds).contains("worlds.pvp." + gone), gone);
        }
        assertEquals(false, yaml(worlds).get("worlds.pvp.pvp"));
        assertEquals(false, yaml(worlds).get("worlds.pvp.blockprot-reloaded.enabled"));
        assertEquals(old, Files.readString(backups().get(0).resolve("modules/world/worlds/config.yml")));

        Files.writeString(worlds, "config-version: 2\nworlds:\n  pvp:\n    difficulty: EASY\n");
        migrate();
        assertEquals("EASY", yaml(worlds).getString("worlds.pvp.difficulty"));
        assertEquals(1, backups().size());
    }

    @Test
    void theDatabaseSwitchIsRemovedAfterATimestampedBackupAndStorageTypeStays() throws IOException {
        String old = "enabled: false\nstorage:\n  type: mysql\n";
        Path database = write("modules/admin/database/config.yml", old);

        migrate();
        migrate();

        assertFalse(yaml(database).contains("enabled"));
        assertEquals("mysql", yaml(database).getString("storage.type"));
        assertEquals(1, backups().size());
        assertTrue(backups().get(0).getFileName().toString().matches(".*_\\d{4}-\\d{2}-\\d{2}_\\d{2}-\\d{2}-\\d{2}"));
        assertEquals(old, Files.readString(backups().get(0).resolve("modules/admin/database/config.yml")));
    }

    @Test
    void theDefaultGreetingDisplayLeavesNoOverrideAndASecondRunChangesNothing() throws IOException {
        Path core = write("config.yml", "theme:\n  prefix: '[ZG]'\n");
        Path claims = write("modules/land/claims/config.yml", "greetings:\n  display: actionbar\n");

        migrate();
        migrate();

        assertFalse(yaml(core).contains("messages.delivery.overrides"));
        assertFalse(yaml(claims).contains("greetings.display"));
        assertEquals(1, backups().size());
    }

    @Test
    void twoMigrationsInTheSameSecondKeepBothBackupsAndWarnAboutNothing() throws IOException {
        Path database = write("modules/admin/database/config.yml", "enabled: false\nstorage:\n  type: mysql\n");
        migrate();
        String again = "enabled: true\nstorage:\n  type: sqlite\n";
        Files.writeString(database, again);
        migrate();

        assertEquals(List.of(), log.stream().filter(line -> line.startsWith("Could not")).toList());
        assertFalse(yaml(database).contains("enabled"));
        assertEquals(2, backups().size());
        assertTrue(backups().stream().anyMatch(b -> read(b.resolve("modules/admin/database/config.yml")).equals(again)));
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
