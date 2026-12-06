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
package dev.zellys.guard.migration;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector2;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.sk89q.worldguard.protection.managers.RegionManager;
import com.sk89q.worldguard.protection.regions.ProtectedCuboidRegion;
import com.sk89q.worldguard.protection.regions.ProtectedPolygonalRegion;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import dev.zellys.guard.common.region.Bounds;
import dev.zellys.guard.region.Cuboid;
import dev.zellys.guard.region.Polygon;
import dev.zellys.guard.region.RegionShape;
import dev.zellys.guard.region.TrustLevel;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.World;

public final class WorldGuardImporter {
    public record Entry(String name, int priority, RegionShape shape, Bounds bounds,
                        Set<UUID> owners, Map<UUID, TrustLevel> members, Map<String, Boolean> flags) {}

    public record Result(List<Entry> regions, int ignored) {}

    private static final Map<String, StateFlag> FLAGS = new LinkedHashMap<>();

    static {
        FLAGS.put("pvp", Flags.PVP);
        FLAGS.put("build", Flags.BUILD);
        FLAGS.put("interact", Flags.INTERACT);
        FLAGS.put("mob-spawning", Flags.MOB_SPAWNING);
        FLAGS.put("fire", Flags.FIRE_SPREAD);
        FLAGS.put("entry", Flags.ENTRY);
    }

    private WorldGuardImporter() {
    }

    public static Result read(List<World> worlds) {
        List<Entry> entries = new ArrayList<>();
        int ignored = 0;
        for (World world : worlds) {
            RegionManager manager = WorldGuard.getInstance().getPlatform().getRegionContainer().get(BukkitAdapter.adapt(world));
            if (manager == null) {
                continue;
            }
            for (ProtectedRegion region : manager.getRegions().values()) {
                Entry entry = convert(world, region);
                if (entry == null) {
                    ignored++;
                } else {
                    entries.add(entry);
                }
            }
        }
        return new Result(entries, ignored);
    }

    private static Entry convert(World world, ProtectedRegion region) {
        BlockVector3 min = region.getMinimumPoint();
        BlockVector3 max = region.getMaximumPoint();
        RegionShape shape;
        if (region instanceof ProtectedCuboidRegion) {
            shape = new Cuboid(min.x(), min.y(), min.z(), max.x(), max.y(), max.z(), world);
        } else if (region instanceof ProtectedPolygonalRegion polygon) {
            List<Location> points = new ArrayList<>();
            for (BlockVector2 point : polygon.getPoints()) {
                points.add(new Location(world, point.x(), min.y(), point.z()));
            }
            shape = new Polygon(points, min.y(), max.y(), world);
        } else {
            return null;
        }
        Set<UUID> owners = java.util.concurrent.ConcurrentHashMap.newKeySet();
        owners.addAll(region.getOwners().getUniqueIds());
        Map<UUID, TrustLevel> members = new java.util.concurrent.ConcurrentHashMap<>();
        for (UUID member : region.getMembers().getUniqueIds()) {
            if (!owners.contains(member)) {
                members.put(member, TrustLevel.BUILD);
            }
        }
        Map<String, Boolean> flags = new LinkedHashMap<>();
        for (Map.Entry<String, StateFlag> flag : FLAGS.entrySet()) {
            StateFlag.State state = region.getFlag(flag.getValue());
            if (state != null) {
                flags.put(flag.getKey(), state == StateFlag.State.ALLOW);
            }
        }
        StateFlag.State tnt = region.getFlag(Flags.TNT);
        StateFlag.State other = region.getFlag(Flags.OTHER_EXPLOSION);
        StateFlag.State creeper = region.getFlag(Flags.CREEPER_EXPLOSION);
        if (tnt == StateFlag.State.DENY || other == StateFlag.State.DENY || creeper == StateFlag.State.DENY) {
            flags.put("explosions", false);
        } else if (tnt == StateFlag.State.ALLOW || other == StateFlag.State.ALLOW || creeper == StateFlag.State.ALLOW) {
            flags.put("explosions", true);
        }
        Bounds bounds = new Bounds(min.x(), min.y(), min.z(), max.x(), max.y(), max.z());
        return new Entry(region.getId(), region.getPriority(), shape, bounds, owners, members, flags);
    }
}
