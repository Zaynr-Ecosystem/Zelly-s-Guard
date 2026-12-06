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
package dev.zellys.guard.player;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.antixray.AntiXrayModule;
import dev.zellys.guard.claim.ClaimBlocks;
import dev.zellys.guard.claim.ClaimExpiry;
import dev.zellys.guard.claim.ClaimInfo;
import dev.zellys.guard.claim.ClaimModule;
import dev.zellys.guard.claim.ClaimNames;
import dev.zellys.guard.graves.GraveManager;
import dev.zellys.guard.graves.GravesModule;
import dev.zellys.guard.link.ClaimLockBridge;
import dev.zellys.guard.pvp.PvPModule;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionManager;
import dev.zellys.guard.region.RegionStore;
import dev.zellys.guard.region.RegionsModule;
import dev.zellys.guard.region.TrustLevel;
import dev.zellys.guard.stones.StoneManager;
import dev.zellys.guard.thread.ThreadRouter;
import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

public final class PlayerDataEraser {
    public record Report(int claimsRemoved, int regionsEdited, int graves) {
    }

    private PlayerDataEraser() {
    }

    public static Report erase(ZellysGuard plugin, UUID id, String name) throws SQLException, IOException {
        RegionsModule regions = module(plugin, "regions", RegionsModule.class);
        int[] touched;
        if (plugin.modules().isEnabled("regions")) {
            touched = regions(regions.manager(), regions.store(), id);
        } else {
            RegionManager stored = new RegionManager();
            RegionStore store = new RegionStore(plugin.database());
            store.loadInto(stored);
            touched = regions(stored, store, id);
            if (regions != null) {
                regions(regions.manager(), null, id);
            }
        }

        ClaimBlocks blocks = ClaimModule.blocks(plugin);
        if (blocks != null) {
            blocks.forget(id);
        }
        ClaimNames names = ClaimModule.names(plugin);
        if (names != null) {
            names.forget(id);
        }
        if (plugin.loggingModule() != null && plugin.loggingModule().database() != null) {
            plugin.loggingModule().database().forgetUnsaved(id, name);
        }
        plugin.database().submit(connection -> deleteRows(connection, id, name));

        int graves;
        GravesModule gravesModule = module(plugin, "graves", GravesModule.class);
        if (plugin.modules().isEnabled("graves")) {
            GraveManager manager = gravesModule.manager();
            graves = manager.of(id).size();
            manager.clear(id);
        } else {
            graves = storedGraves(dev.zellys.guard.config.ModuleLayout.dataFile(plugin.getDataFolder(), "graves", "graves.yml"), id);
        }

        ClaimLockBridge.forget(plugin, id);
        AntiXrayModule antiXray = module(plugin, "antixray", AntiXrayModule.class);
        AntiXrayModule.erase(dev.zellys.guard.config.ModuleLayout.dataFile(plugin.getDataFolder(), "antixray", "antixray.txt").toPath(),
                plugin.modules().isEnabled("antixray") ? antiXray.model() : null, id);

        PvPModule pvp = module(plugin, "pvp", PvPModule.class);
        Player online = plugin.getServer().getPlayer(id);
        if (pvp != null && pvp.manager() != null) {
            pvp.manager().forget(id);
        }
        if (online != null) {
            ThreadRouter.owner(plugin, online, () -> dev.zellys.guard.pvp.PvPManager.forgetStored(online));
        }
        return new Report(touched[0], touched[1], graves);
    }

    private static <T> T module(ZellysGuard plugin, String id, Class<T> type) {
        return plugin.modules().get(id).filter(type::isInstance).map(type::cast).orElse(null);
    }

    static int[] regions(RegionManager manager, RegionStore store, UUID id) {
        int before = manager.all().size();
        int edited = 0;
        for (Region region : manager.all()) {
            if (manager.getRegion(region.id()) == null
                    || !region.owners().contains(id) && !region.trust().containsKey(id)) {
                continue;
            }
            boolean sole = region.owners().contains(id) && region.owners().size() == 1;
            if (sole && (ClaimInfo.isClaim(region) || region.name().startsWith(StoneManager.PREFIX))) {
                ClaimExpiry.removeWithChildren(manager, store, region);
                continue;
            }
            Set<UUID> owners = ConcurrentHashMap.newKeySet();
            owners.addAll(new HashSet<>(region.owners()));
            owners.remove(id);
            Map<UUID, TrustLevel> trust = new ConcurrentHashMap<>(region.trust());
            trust.remove(id);
            Region cleaned = new Region(region.id(), region.name(), region.priority(), region.parent(), owners, trust,
                    region.flags(), region.shape(), region.createdAt(), System.currentTimeMillis(), region.welcomeText());
            manager.removeRegion(region.id());
            manager.addRegion(cleaned);
            if (store != null) {
                store.save(cleaned);
            }
            edited++;
        }
        return new int[] {before - manager.all().size(), edited};
    }

    static void deleteRows(Connection connection, UUID id, String name) throws SQLException {
        for (String table : new String[] {"claim_blocks", "claim_names", "region_members"}) {
            try (PreparedStatement delete = connection.prepareStatement("DELETE FROM " + table + " WHERE player_id = ?")) {
                delete.setString(1, id.toString());
                delete.executeUpdate();
            }
        }
        try (PreparedStatement delete = connection.prepareStatement(
                "DELETE FROM guard_logs WHERE actor_uuid = ? OR LOWER(actor_name) = LOWER(?)")) {
            delete.setString(1, id.toString());
            delete.setString(2, name == null || name.isBlank() ? id.toString() : name);
            delete.executeUpdate();
        }
    }

    public static UUID findStored(Connection connection, String name) throws SQLException {
        for (String query : new String[] {
                "SELECT player_id FROM claim_names WHERE LOWER(name) = LOWER(?)",
                "SELECT actor_uuid FROM guard_logs WHERE LOWER(actor_name) = LOWER(?) ORDER BY created_at DESC LIMIT 1"}) {
            try (PreparedStatement select = connection.prepareStatement(query)) {
                select.setString(1, name);
                try (ResultSet found = select.executeQuery()) {
                    while (found.next()) {
                        try {
                            return UUID.fromString(found.getString(1));
                        } catch (IllegalArgumentException notAPlayer) {
                            continue;
                        }
                    }
                }
            }
        }
        return null;
    }

    static int storedGraves(File file, UUID id) throws IOException {
        if (!file.isFile()) {
            return 0;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        int removed = 0;
        for (String key : yaml.getKeys(false)) {
            if (id.toString().equals(yaml.getString(key + ".owner"))) {
                yaml.set(key, null);
                removed++;
            }
        }
        if (removed > 0) {
            yaml.save(file);
        }
        return removed;
    }
}
