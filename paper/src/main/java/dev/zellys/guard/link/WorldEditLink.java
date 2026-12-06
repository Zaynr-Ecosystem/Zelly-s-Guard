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

import com.sk89q.worldedit.IncompleteRegionException;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector3;
import dev.zellys.guard.common.region.Bounds;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class WorldEditLink {
    private static final boolean API_PRESENT = apiPresent();

    private WorldEditLink() {
    }

    public static @Nullable Bounds selection(@NotNull Player player) {
        if (!API_PRESENT || !Bukkit.getPluginManager().isPluginEnabled("WorldEdit")) {
            return null;
        }
        return Access.selection(player);
    }

    private static boolean apiPresent() {
        try {
            Class.forName("com.sk89q.worldedit.WorldEdit", false, WorldEditLink.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException notInstalled) {
            return false;
        }
    }

    private static final class Access {
        private static Bounds selection(Player player) {
            try {
                var session = WorldEdit.getInstance().getSessionManager().get(BukkitAdapter.adapt(player));
                var region = session.getSelection(BukkitAdapter.adapt(player.getWorld()));
                BlockVector3 min = region.getMinimumPoint();
                BlockVector3 max = region.getMaximumPoint();
                return new Bounds(min.x(), min.y(), min.z(), max.x(), max.y(), max.z());
            } catch (IncompleteRegionException noSelection) {
                return null;
            }
        }
    }
}
