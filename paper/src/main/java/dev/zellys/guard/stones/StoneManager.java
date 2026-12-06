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
package dev.zellys.guard.stones;

import dev.zellys.guard.common.region.Bounds;
import dev.zellys.guard.region.Cuboid;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionFlags;
import dev.zellys.guard.region.RegionManager;
import dev.zellys.guard.region.RegionStore;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

public final class StoneManager {
    public enum Result {
        CREATED,
        OVERLAP,
        LIMIT
    }

    record Placement(StoneTier tier, boolean unknown) {
        static final Placement NORMAL = new Placement(null, false);
        static final Placement UNKNOWN = new Placement(null, true);
    }

    public static final String PREFIX = "stone|";
    private static final int STONE_PRIORITY = 10;

    private final RegionManager regions;
    private final RegionStore store;
    private volatile StoneSettings settings;

    public StoneManager(RegionManager regions, RegionStore store, StoneSettings settings) {
        this.regions = regions;
        this.store = store;
        this.settings = settings;
    }

    public void apply(StoneSettings settings) {
        this.settings = settings;
    }

    public Map<String, StoneTier> tiers() {
        return settings.tiers();
    }

    public int maxPerPlayer() {
        return settings.maxPerPlayer();
    }

    boolean dropOnBreak() {
        return settings.dropOnBreak();
    }

    StoneTier tierFor(Material material) {
        return settings.tierFor(material);
    }

    Placement placement(String tag, Material placed) {
        StoneSettings current = settings;
        if (tag != null) {
            StoneTier tier = current.tiers().get(tag);
            return tier != null && tier.material() == placed ? new Placement(tier, false) : Placement.UNKNOWN;
        }
        StoneTier legacy = current.requireTag() ? null : current.tierFor(placed);
        return legacy == null ? Placement.NORMAL : new Placement(legacy, false);
    }

    public Region regionAt(Block block) {
        String name = nameFor(block);
        for (Region region : regions.getRegionsAt(block.getLocation())) {
            if (region.name().equals(name)) {
                return region;
            }
        }
        return null;
    }

    public Result create(Player player, Block block, StoneTier tier) {
        World world = block.getWorld();
        Bounds bounds = Bounds.around(block.getX(), block.getY(), block.getZ(), tier.radiusX(), tier.radiusY(),
                tier.radiusZ(), world.getMinHeight(), world.getMaxHeight() - 1);
        UUID owner = player.getUniqueId();
        if (dev.zellys.guard.link.WorldGuardLink.overlapsForeignRegion(player, world, bounds)) {
            return Result.OVERLAP;
        }
        int owned = 0;
        for (Region region : regions.all()) {
            boolean mine = region.owners().contains(owner);
            if (mine && region.name().startsWith(PREFIX)) {
                owned++;
            }
            if (!mine && region.shape() instanceof Cuboid cuboid && cuboid.world().equals(world)
                    && cuboid.bounds().intersects(bounds)) {
                return Result.OVERLAP;
            }
        }
        int limit = dev.zellys.guard.link.LuckPermsHook.getMetaInt(player, "guard.stones.max", maxPerPlayer());
        if (owned >= limit) {
            return Result.LIMIT;
        }
        Set<UUID> owners = ConcurrentHashMap.newKeySet();
        owners.add(owner);
        long now = System.currentTimeMillis();
        Region region = new Region(UUID.randomUUID(), nameFor(block), STONE_PRIORITY, null, owners,
                new ConcurrentHashMap<>(), new RegionFlags(),
                new Cuboid(bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ(), world),
                now, now, null);
        regions.addRegion(region);
        store.save(region);
        return Result.CREATED;
    }

    public void remove(Region region) {
        regions.removeRegion(region.id());
        store.delete(region.id());
    }

    private static String nameFor(Block block) {
        return PREFIX + block.getWorld().getName() + "|" + block.getX() + "|" + block.getY() + "|" + block.getZ();
    }
}
