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
package dev.zellys.guard.link;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.bukkit.WorldGuardPlugin;
import com.sk89q.worldguard.protection.managers.RegionManager;
import com.sk89q.worldguard.protection.regions.ProtectedCuboidRegion;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import dev.zellys.guard.common.region.Bounds;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class WorldGuardLink {
    private static final String PROBE_ID = "zguard-probe";
    private static final boolean API_PRESENT = apiPresent();

    private WorldGuardLink() {}

    public static boolean overlapsForeignRegion(@NotNull Player player, @NotNull World world, @NotNull Bounds bounds) {
        if (!API_PRESENT || !Bukkit.getPluginManager().isPluginEnabled("WorldGuard")) {
            return false;
        }
        return Access.overlapsForeignRegion(player, world, bounds);
    }

    private static boolean apiPresent() {
        try {
            Class.forName("com.sk89q.worldguard.WorldGuard", false, WorldGuardLink.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException notInstalled) {
            return false;
        }
    }

    private static final class Access {
        private static boolean overlapsForeignRegion(Player player, World world, Bounds bounds) {
            RegionManager manager = WorldGuard.getInstance().getPlatform().getRegionContainer().get(BukkitAdapter.adapt(world));
            if (manager == null) {
                return false;
            }
            ProtectedCuboidRegion probe = new ProtectedCuboidRegion(PROBE_ID,
                BlockVector3.at(bounds.minX(), bounds.minY(), bounds.minZ()),
                BlockVector3.at(bounds.maxX(), bounds.maxY(), bounds.maxZ()));
            var localPlayer = WorldGuardPlugin.inst().wrapPlayer(player);
            for (ProtectedRegion region : manager.getApplicableRegions(probe)) {
                if (!ProtectedRegion.GLOBAL_REGION.equals(region.getId()) && !region.isOwner(localPlayer)) {
                    return true;
                }
            }
            return false;
        }
    }
}
