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
package dev.zellys.guard.claim;

import dev.zellys.guard.storage.Database;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ClaimNames {
    private final Database database;
    private final Map<UUID, String> names = new ConcurrentHashMap<>();

    public ClaimNames(Database database) {
        this.database = database;
    }

    public void load() throws SQLException {
        if (database == null) {
            return;
        }
        try (Connection connection = database.connection(); Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("SELECT player_id, name FROM claim_names")) {
            while (rs.next()) {
                names.put(UUID.fromString(rs.getString("player_id")), rs.getString("name"));
            }
        }
    }

    public String get(UUID player) {
        return names.get(player);
    }

    public void forget(UUID player) {
        names.remove(player);
    }

    public void remember(UUID player, String name) {
        if (name == null || name.isBlank() || name.equals(names.get(player))) {
            return;
        }
        names.put(player, name);
        if (database == null) {
            return;
        }
        database.submit(connection -> {
            try (PreparedStatement delete = connection.prepareStatement("DELETE FROM claim_names WHERE player_id = ?")) {
                delete.setString(1, player.toString());
                delete.executeUpdate();
            }
            try (PreparedStatement insert = connection.prepareStatement("INSERT INTO claim_names (player_id, name) VALUES (?, ?)")) {
                insert.setString(1, player.toString());
                insert.setString(2, name);
                insert.executeUpdate();
            }
        });
    }
}
