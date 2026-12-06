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

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

public final class ShapeCodec {

    private ShapeCodec() {
    }

    public static String encode(RegionShape shape) {
        if (shape instanceof Cuboid c) {
            return "cuboid|" + c.world().getName() + "|" + c.minX() + "|" + c.minY() + "|" + c.minZ()
                    + "|" + c.maxX() + "|" + c.maxY() + "|" + c.maxZ();
        }
        if (shape instanceof Polygon p) {
            StringBuilder points = new StringBuilder();
            for (Location point : p.points()) {
                if (points.length() > 0) {
                    points.append(';');
                }
                points.append(point.getX()).append(':').append(point.getZ());
            }
            return "polygon|" + p.world().getName() + "|" + p.minY() + "|" + p.maxY() + "|" + points;
        }
        if (shape instanceof GlobalRegion g) {
            return "global|" + g.world().getName();
        }
        throw new IllegalArgumentException(shape.getClass().getName());
    }

    public static RegionShape decode(String text) {
        if (text == null) {
            return null;
        }
        String[] parts = text.split("\\|", -1);
        World world = parts.length > 1 ? Bukkit.getWorld(parts[1]) : null;
        if (world == null) {
            return null;
        }
        try {
            switch (parts[0]) {
                case "cuboid":
                    return new Cuboid(Integer.parseInt(parts[2]), Integer.parseInt(parts[3]), Integer.parseInt(parts[4]),
                            Integer.parseInt(parts[5]), Integer.parseInt(parts[6]), Integer.parseInt(parts[7]), world);
                case "polygon":
                    List<Location> points = new ArrayList<>();
                    for (String pair : parts[4].split(";")) {
                        String[] xz = pair.split(":");
                        points.add(new Location(world, Double.parseDouble(xz[0]), 0, Double.parseDouble(xz[1])));
                    }
                    return new Polygon(points, Integer.parseInt(parts[2]), Integer.parseInt(parts[3]), world);
                case "global":
                    return new GlobalRegion(world);
                default:
                    return null;
            }
        } catch (RuntimeException e) {
            return null;
        }
    }
}