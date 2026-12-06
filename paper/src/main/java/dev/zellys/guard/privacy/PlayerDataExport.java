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
package dev.zellys.guard.privacy;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.config.ModuleLayout;
import dev.zellys.guard.graves.GraveManager;
import dev.zellys.guard.graves.GravesModule;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.NotNull;

/** What Guard stores about one player, for {@code /zg data view|export} and {@code /zg mydata}. */
public final class PlayerDataExport {
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC);

    /** A region the player owns or is trusted in. */
    public record Membership(String region, String level) {
    }

    public record Snapshot(UUID id, String name, String claimName, Double claimBlocksEarned, Integer claimBlocksBonus,
                           List<Membership> regions, int loggedActions, long firstAction, long lastAction, int graves) {
        public boolean empty() {
            return claimName == null && claimBlocksEarned == null && regions.isEmpty() && loggedActions == 0 && graves == 0;
        }
    }

    private PlayerDataExport() {
    }

    public static @NotNull CompletableFuture<Snapshot> collect(@NotNull ZellysGuard plugin, @NotNull UUID id, String name) {
        int graves = graves(plugin, id);
        return plugin.database().query(connection -> read(connection, id, name, graves));
    }

    static Snapshot read(Connection connection, UUID id, String name, int graves) throws SQLException {
        String claimName = null;
        try (PreparedStatement select = connection.prepareStatement("SELECT name FROM claim_names WHERE player_id = ?")) {
            select.setString(1, id.toString());
            try (ResultSet row = select.executeQuery()) {
                if (row.next()) {
                    claimName = row.getString(1);
                }
            }
        }
        Double earned = null;
        Integer bonus = null;
        try (PreparedStatement select = connection.prepareStatement("SELECT accrued, bonus FROM claim_blocks WHERE player_id = ?")) {
            select.setString(1, id.toString());
            try (ResultSet row = select.executeQuery()) {
                if (row.next()) {
                    earned = row.getDouble(1);
                    bonus = row.getInt(2);
                }
            }
        }
        List<Membership> regions = new ArrayList<>();
        try (PreparedStatement select = connection.prepareStatement(
                "SELECT r.name, m.trust_level FROM region_members m JOIN regions r ON r.id = m.region_id WHERE m.player_id = ? ORDER BY r.name")) {
            select.setString(1, id.toString());
            try (ResultSet row = select.executeQuery()) {
                while (row.next()) {
                    regions.add(new Membership(row.getString(1), row.getString(2)));
                }
            }
        }
        int actions = 0;
        long first = 0;
        long last = 0;
        try (PreparedStatement select = connection.prepareStatement(
                "SELECT COUNT(*), MIN(created_at), MAX(created_at) FROM guard_logs WHERE actor_uuid = ?")) {
            select.setString(1, id.toString());
            try (ResultSet row = select.executeQuery()) {
                if (row.next()) {
                    actions = row.getInt(1);
                    first = row.getLong(2);
                    last = row.getLong(3);
                }
            }
        }
        return new Snapshot(id, name, claimName, earned, bonus, regions, actions, first, last, graves);
    }

    private static int graves(ZellysGuard plugin, UUID id) {
        try {
            if (plugin.modules().isEnabled("graves")) {
                GravesModule module = plugin.modules().get("graves").filter(GravesModule.class::isInstance)
                        .map(GravesModule.class::cast).orElse(null);
                GraveManager manager = module == null ? null : module.manager();
                if (manager != null) {
                    return manager.of(id).size();
                }
            }
            return storedGraves(ModuleLayout.dataFile(plugin.getDataFolder(), "graves", "graves.yml"), id);
        } catch (RuntimeException unavailable) {
            return 0;
        }
    }

    public static int storedGraves(File file, UUID id) {
        if (!file.isFile()) {
            return 0;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        int count = 0;
        for (String key : yaml.getKeys(false)) {
            if (id.toString().equals(yaml.getString(key + ".owner"))) {
                count++;
            }
        }
        return count;
    }

    /** The export as plain YAML data: no password, no address, only what Guard itself stores. */
    public static @NotNull Map<String, Object> toMap(@NotNull Snapshot data) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("player", data.id().toString());
        map.put("name", data.name());
        map.put("claim-name", data.claimName());
        if (data.claimBlocksEarned() != null) {
            Map<String, Object> blocks = new LinkedHashMap<>();
            blocks.put("earned", data.claimBlocksEarned());
            blocks.put("bonus", data.claimBlocksBonus());
            map.put("claim-blocks", blocks);
        }
        List<Map<String, Object>> regions = new ArrayList<>();
        for (Membership membership : data.regions()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            if ("OWNER".equals(membership.level())) {
                entry.put("region", membership.region());
            }
            entry.put("level", membership.level());
            regions.add(entry);
        }
        map.put("regions", regions);
        Map<String, Object> actions = new LinkedHashMap<>();
        actions.put("count", data.loggedActions());
        actions.put("first", data.firstAction() == 0 ? null : Instant.ofEpochMilli(data.firstAction()).toString());
        actions.put("last", data.lastAction() == 0 ? null : Instant.ofEpochMilli(data.lastAction()).toString());
        map.put("logged-actions", actions);
        map.put("graves", data.graves());
        return map;
    }

    /** Writes {@code data/exports/<uuid>-<time>.yml} and returns it. */
    public static @NotNull Path write(@NotNull Path dataFolder, @NotNull Snapshot data) throws IOException {
        Path folder = dataFolder.resolve("data").resolve("exports");
        Files.createDirectories(folder);
        Path file = folder.resolve(data.id() + "-" + STAMP.format(Instant.now()) + ".yml");
        YamlConfiguration yaml = new YamlConfiguration();
        toMap(data).forEach(yaml::set);
        Files.writeString(file, yaml.saveToString());
        return file;
    }
}
