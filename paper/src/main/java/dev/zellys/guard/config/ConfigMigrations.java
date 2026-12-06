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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

final class ConfigMigrations {
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static final List<String> GREETING_KEYS = List.of("claim.greeting_message", "claim.farewell_message");

    private static final List<String> UNAPPLIED_WORLD_KEYS = List.of("environment", "chat-profile", "tab-profile",
            "death-profile", "resource-pack-profile", "item-transfer", "economy-profile", "difficulty", "game-mode",
            "respawn-world", "spawn", "border", "blockprot-reloaded.max-locks");

    private ConfigMigrations() {
    }

    static void run(Path root, Function<String, Path> resolve, Consumer<String> info, Consumer<String> warn) {
        Path rootFile = resolve.apply("config.yml");
        Path claimsFile = resolve.apply(ConfigFiles.moduleFile("claims"));
        Path worldsFile = resolve.apply(ConfigFiles.moduleFile("worlds"));
        YamlConfiguration core = load(rootFile);
        YamlConfiguration claims = load(claimsFile);
        YamlConfiguration worlds = load(worldsFile);
        Map<Path, YamlConfiguration> changed = new LinkedHashMap<>();

        // The database module has no switch: storage.type is what chooses the storage.
        Path databaseFile = resolve.apply(ConfigFiles.moduleFile("database"));
        YamlConfiguration database = load(databaseFile);
        if (database.contains("enabled", true)) {
            database.set("enabled", null);
            changed.put(databaseFile, database);
        }

        String prefix = core.getString("theme.prefix");
        if (prefix != null && prefix.contains("[Zg]")) {
            core.set("theme.prefix", prefix.replace("[Zg]", "[ZG]"));
            changed.put(rootFile, core);
        }

        // Paged menus fill their rows by themselves: the padding and paged width settings are gone.
        for (String key : List.of("dialog_paged_min_slots", "dialog_paged_button_width")) {
            if (core.contains(key, true)) {
                core.set(key, null);
                changed.put(rootFile, core);
            }
        }

        if (claims.contains("greetings.display", true)) {
            String display = String.valueOf(claims.get("greetings.display")).toLowerCase(java.util.Locale.ROOT);
            if (display.equals("chat") || display.equals("title")) {
                for (String key : GREETING_KEYS) {
                    core.set("messages.delivery.overrides." + key, display);
                }
                changed.put(rootFile, core);
            }
            claims.set("greetings.display", null);
            changed.put(claimsFile, claims);
        }

        ConfigurationSection profiles = worlds.getConfigurationSection("worlds");
        if (profiles != null) {
            for (String id : profiles.getKeys(false)) {
                ConfigurationSection profile = profiles.getConfigurationSection(id);
                ConfigurationSection old = profile == null ? null : profile.getConfigurationSection("blockprot");
                if (old == null) {
                    continue;
                }
                if (!profile.isConfigurationSection("blockprot-reloaded")) {
                    ConfigurationSection renamed = profile.createSection("blockprot-reloaded");
                    old.getValues(false).forEach(renamed::set);
                }
                profile.set("blockprot", null);
                changed.put(worldsFile, worlds);
            }
        }

        boolean resetWorlds = profiles != null && worlds.getInt("config-version", 1) < 2;
        if (resetWorlds) {
            for (String id : profiles.getKeys(false)) {
                UNAPPLIED_WORLD_KEYS.forEach(key -> worlds.set("worlds." + id + "." + key, null));
            }
            worlds.set("config-version", 2);
            changed.put(worldsFile, worlds);
        }

        if (changed.isEmpty()) {
            return;
        }
        Path backup = root.resolve("backups").resolve("pre-rename_" + STAMP.format(LocalDateTime.now()));
        for (int copyNumber = 2; Files.exists(backup); copyNumber++) {
            backup = root.resolve("backups").resolve("pre-rename_" + STAMP.format(LocalDateTime.now()) + "-" + copyNumber);
        }
        try {
            for (Path file : changed.keySet()) {
                if (!Files.exists(file)) {
                    continue;
                }
                Path copy = backup.resolve(root.relativize(file));
                Files.createDirectories(copy.getParent());
                Files.copy(file, copy);
            }
            for (Map.Entry<Path, YamlConfiguration> entry : changed.entrySet()) {
                entry.getValue().save(entry.getKey().toFile());
            }
            info.accept("Migrated old config keys; the previous files are in " + root.relativize(backup) + ".");
            if (resetWorlds) {
                info.accept("World profiles: keys Guard never applied were removed or reset. Set them again in /zg worlds.");
            }
        } catch (IOException e) {
            warn.accept("Could not migrate the old config keys: " + e.getMessage() + ". Backup folder: " + backup);
        }
    }

    private static YamlConfiguration load(Path file) {
        return YamlConfiguration.loadConfiguration(file.toFile());
    }
}
