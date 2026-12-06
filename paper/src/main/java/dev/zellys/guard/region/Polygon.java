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
import dev.zellys.guard.common.region.PolygonMath;
import java.util.List;

public record Polygon(List<Location> points, int minY, int maxY, org.bukkit.World world) implements RegionShape {
    @Override
    public boolean contains(Location loc) {
        if (!loc.getWorld().equals(world)) return false;
        if (loc.getY() < minY || loc.getY() > maxY) return false;
        double[] xs = new double[points.size()];
        double[] zs = new double[points.size()];
        for (int i = 0; i < xs.length; i++) {
            xs[i] = points.get(i).getX();
            zs[i] = points.get(i).getZ();
        }
        return PolygonMath.contains(xs, zs, loc.getX(), loc.getZ());
    }

    /**
     * The box around every point and the height range. Claim overlap checks use it, so a claim that only touches a concave
     * notch of an imported polygon is refused too (the safe side for admin areas).
     */
    public dev.zellys.guard.common.region.Bounds bounds() {
        int minX = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (Location point : points) {
            minX = Math.min(minX, point.getBlockX());
            minZ = Math.min(minZ, point.getBlockZ());
            maxX = Math.max(maxX, point.getBlockX());
            maxZ = Math.max(maxZ, point.getBlockZ());
        }
        return new dev.zellys.guard.common.region.Bounds(minX, minY, minZ, maxX, maxY, maxZ);
    }
}