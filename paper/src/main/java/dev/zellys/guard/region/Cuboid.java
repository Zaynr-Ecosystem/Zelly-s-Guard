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

import org.bukkit.Location;

public record Cuboid(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, org.bukkit.World world) implements RegionShape {
    @Override
    public boolean contains(Location loc) {
        if (!loc.getWorld().equals(world)) return false;
        return loc.getX() >= minX && loc.getX() <= maxX &&
               loc.getY() >= minY && loc.getY() <= maxY &&
               loc.getZ() >= minZ && loc.getZ() <= maxZ;
    }

    public dev.zellys.guard.common.region.Bounds bounds() {
        return new dev.zellys.guard.common.region.Bounds(minX, minY, minZ, maxX, maxY, maxZ);
    }
}
