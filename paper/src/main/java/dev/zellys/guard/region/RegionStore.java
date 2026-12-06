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
package dev.zellys.guard.region;

import dev.zellys.guard.storage.Database;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class RegionStore {
    private static final String OWNER = "OWNER";

    private final Database database;

    public RegionStore(Database database) {
        this.database = database;
    }

    public void save(Region region) {
        database.submit(connection -> {
            deleteRows(connection, region.id());
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO regions (id, name, priority, parent, shape, created_at, updated_at, welcome_text) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, region.id().toString());
                ps.setString(2, region.name());
                ps.setInt(3, region.priority());
                ps.setString(4, region.parent() == null ? null : region.parent().toString());
                ps.setString(5, ShapeCodec.encode(region.shape()));
                ps.setLong(6, region.createdAt());
                ps.setLong(7, region.updatedAt());
                ps.setString(8, region.welcomeText());
                ps.executeUpdate();
            }
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO region_members (region_id, player_id, trust_level) VALUES (?, ?, ?)")) {
                for (UUID owner : region.owners()) {
                    ps.setString(1, region.id().toString());
                    ps.setString(2, owner.toString());
                    ps.setString(3, OWNER);
                    ps.executeUpdate();
                }
                for (Map.Entry<UUID, TrustLevel> member : region.trust().entrySet()) {
                    if (region.owners().contains(member.getKey()) || member.getValue() == TrustLevel.NONE) {
                        continue;
                    }
                    ps.setString(1, region.id().toString());
                    ps.setString(2, member.getKey().toString());
                    ps.setString(3, member.getValue().name());
                    ps.executeUpdate();
                }
            }
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO region_flags (region_id, flag_name, flag_value) VALUES (?, ?, ?)")) {
                for (Map.Entry<String, Object> flag : region.flags().all().entrySet()) {
                    ps.setString(1, region.id().toString());
                    ps.setString(2, flag.getKey());
                    ps.setString(3, String.valueOf(flag.getValue()));
                    ps.executeUpdate();
                }
            }
        });
    }

    public void delete(UUID id) {
        database.submit(connection -> deleteRows(connection, id));
    }

    public int loadInto(RegionManager manager) throws SQLException {
        Map<UUID, Region> pending = new HashMap<>();
        try (Connection connection = database.connection(); Statement statement = connection.createStatement()) {
            try (ResultSet rs = statement.executeQuery(
                    "SELECT id, name, priority, parent, shape, created_at, updated_at, welcome_text FROM regions")) {
                while (rs.next()) {
                    RegionShape shape = ShapeCodec.decode(rs.getString("shape"));
                    if (shape == null) {
                        continue;
                    }
                    UUID id = UUID.fromString(rs.getString("id"));
                    String parent = rs.getString("parent");
                    pending.put(id, new Region(id, rs.getString("name"), rs.getInt("priority"),
                            parent == null ? null : UUID.fromString(parent),
                            ConcurrentHashMap.newKeySet(), new ConcurrentHashMap<>(), new RegionFlags(), shape,
                            rs.getLong("created_at"), rs.getLong("updated_at"), rs.getString("welcome_text")));
                }
            }
            try (ResultSet rs = statement.executeQuery("SELECT region_id, player_id, trust_level FROM region_members")) {
                while (rs.next()) {
                    Region region = pending.get(UUID.fromString(rs.getString("region_id")));
                    if (region == null) {
                        continue;
                    }
                    UUID player = UUID.fromString(rs.getString("player_id"));
                    TrustLevel level = TrustLevel.parse(rs.getString("trust_level"));
                    if (level == TrustLevel.OWNER) {
                        region.owners().add(player);
                    } else {
                        region.trust().put(player, level == null || level == TrustLevel.NONE ? TrustLevel.BUILD : level);
                    }
                }
            }
            try (ResultSet rs = statement.executeQuery("SELECT region_id, flag_name, flag_value FROM region_flags")) {
                while (rs.next()) {
                    Region region = pending.get(UUID.fromString(rs.getString("region_id")));
                    if (region != null) {
                        region.flags().set(rs.getString("flag_name"), rs.getString("flag_value"));
                    }
                }
            }
        }
        pending.values().forEach(manager::addRegion);
        return pending.size();
    }

    private static void deleteRows(Connection connection, UUID id) throws SQLException {
        for (String table : new String[] {"region_flags", "region_members"}) {
            try (PreparedStatement ps = connection.prepareStatement("DELETE FROM " + table + " WHERE region_id = ?")) {
                ps.setString(1, id.toString());
                ps.executeUpdate();
            }
        }
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM regions WHERE id = ?")) {
            ps.setString(1, id.toString());
            ps.executeUpdate();
        }
    }
}