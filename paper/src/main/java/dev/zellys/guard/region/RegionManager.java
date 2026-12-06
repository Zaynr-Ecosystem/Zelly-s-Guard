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

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;

public class RegionManager {
    private final Map<UUID, Region> regions = new ConcurrentHashMap<>();
    private final SpatialIndex index = new SpatialIndex();
    private java.util.function.BiPredicate<String, Boolean> flagDefaults;

    public void setFlagDefaults(java.util.function.BiPredicate<String, Boolean> config) {
        this.flagDefaults = config;
    }

    public java.util.function.BiPredicate<String, Boolean> flagDefaults() {
        return flagDefaults;
    }

    public void addRegion(Region r) {
        regions.put(r.id(), r);
        index.add(r);
    }

    public void removeRegion(UUID id) {
        Region r = regions.remove(id);
        if (r != null) {
            index.remove(r);
        }
    }

    public Region getRegion(UUID id) {
        return regions.get(id);
    }

    public Region findByName(String name) {
        for (Region r : regions.values()) {
            if (r.name().equals(name)) {
                return r;
            }
        }
        return null;
    }

    public Collection<Region> all() {
        return List.copyOf(regions.values());
    }

    public List<Region> getRegionsAt(Location loc) {
        return index.getIntersecting(loc);
    }

    public boolean allows(Region region, java.util.UUID player, TrustLevel needed) {
        if (region.allows(player, needed)) {
            return true;
        }
        if (region.parent() == null || !region.flags().bool("inherit", true)) {
            return false;
        }
        Region parent = regions.get(region.parent());
        return parent != null && parent.allows(player, needed);
    }

    public Region global(org.bukkit.World world) {
        for (Region region : regions.values()) {
            if (region.shape() instanceof GlobalRegion g && g.world().equals(world)) {
                return region;
            }
        }
        return null;
    }

    public Object flagAt(Location loc, String flag) {
        Region highest = highestAt(loc);
        Region region = highest;
        for (int depth = 0; region != null && depth < 16; depth++) {
            if (region.flags().has(flag)) {
                return region.flags().get(flag);
            }
            region = region.parent() == null ? null : regions.get(region.parent());
        }
        if (flagDefaults != null) {
            Object fallback = FlagRegistry.defaultValue(highest, flag, flagDefaults);
            if (fallback != null) {
                return fallback;
            }
        }
        Region global = loc.getWorld() == null ? null : global(loc.getWorld());
        return global == null ? null : global.flags().get(flag);
    }

    public Object explicitFlag(Region start, String flag) {
        Region region = start;
        for (int depth = 0; region != null && depth < 16; depth++) {
            if (region.flags().has(flag)) {
                return region.flags().get(flag);
            }
            region = region.parent() == null ? null : regions.get(region.parent());
        }
        return null;
    }

    public java.util.List<Region> childrenOf(java.util.UUID parent) {
        java.util.List<Region> children = new java.util.ArrayList<>();
        for (Region region : regions.values()) {
            if (parent.equals(region.parent())) {
                children.add(region);
            }
        }
        return children;
    }

    public Region highestAt(Location loc) {
        Region best = null;
        for (Region r : index.getIntersecting(loc)) {
            if (best == null || r.priority() > best.priority()) {
                best = r;
            }
        }
        return best;
    }
}