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

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.region.Cuboid;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionManager;
import dev.zellys.guard.storage.Database;
import dev.zellys.guard.thread.ThreadRouter;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class ClaimBlocks {
    public record Balance(double accrued, int bonus) {}

    private final ZellysGuard plugin;
    private final Database database;
    private final Map<UUID, Balance> balances = new ConcurrentHashMap<>();
    private ScheduledTask task;

    public ClaimBlocks(ZellysGuard plugin, Database database) {
        this.plugin = plugin;
        this.database = database;
    }

    public void start() throws SQLException {
        if (database != null) {
            try (Connection connection = database.connection(); Statement statement = connection.createStatement();
                 ResultSet rs = statement.executeQuery("SELECT player_id, accrued, bonus FROM claim_blocks")) {
                while (rs.next()) {
                    balances.put(UUID.fromString(rs.getString("player_id")), new Balance(rs.getDouble("accrued"), rs.getInt("bonus")));
                }
            }
        }
        task = ThreadRouter.asyncRepeating(plugin, 60_000L, this::accrueOnline);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    public boolean enabled() {
        return plugin.guardConfig().claimsBlocksEnabled();
    }

    void accrueOnline() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            accrue(player.getUniqueId(), 1);
        }
    }

    public void accrue(UUID player, int minutes) {
        int perHour = Math.max(0, plugin.guardConfig().claimsBlocksPerHour());
        int max = Math.max(0, plugin.guardConfig().claimsBlocksMaxAccrued());
        Balance current = balance(player);
        double next = Math.min(max, current.accrued() + perHour * minutes / 60.0);
        if (next != current.accrued()) {
            store(player, new Balance(next, current.bonus()));
        }
    }

    public Balance balance(UUID player) {
        return balances.getOrDefault(player, new Balance(0, 0));
    }

    public int total(UUID player) {
        Balance b = balance(player);
        return Math.max(0, plugin.guardConfig().claimsStartingBlocks() + (int) Math.floor(b.accrued()) + b.bonus());
    }

    public static int used(RegionManager manager, UUID player) {
        int used = 0;
        for (Region region : manager.all()) {
            if (region.name().startsWith("claim|") && region.owners().contains(player) && region.shape() instanceof Cuboid c) {
                used += area(c);
            }
        }
        return used;
    }

    public static int area(Cuboid c) {
        return (c.maxX() - c.minX() + 1) * (c.maxZ() - c.minZ() + 1);
    }

    public int available(RegionManager manager, UUID player) {
        return total(player) - used(manager, player);
    }

    public void forget(UUID player) {
        balances.remove(player);
    }

    public int adjustBonus(UUID player, int delta) {
        Balance current = balance(player);
        Balance next = new Balance(current.accrued(), current.bonus() + delta);
        store(player, next);
        return next.bonus();
    }

    private void store(UUID player, Balance balance) {
        balances.put(player, balance);
        if (database == null) {
            return;
        }
        database.submit(connection -> {
            try (PreparedStatement delete = connection.prepareStatement("DELETE FROM claim_blocks WHERE player_id = ?")) {
                delete.setString(1, player.toString());
                delete.executeUpdate();
            }
            try (PreparedStatement insert = connection.prepareStatement("INSERT INTO claim_blocks (player_id, accrued, bonus) VALUES (?, ?, ?)")) {
                insert.setString(1, player.toString());
                insert.setDouble(2, balance.accrued());
                insert.setInt(3, balance.bonus());
                insert.executeUpdate();
            }
        });
    }
}
