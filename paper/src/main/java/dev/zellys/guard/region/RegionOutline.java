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

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.thread.ThreadRouter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;

public final class RegionOutline {
    private static final int MAX_POINTS = 400;

    private RegionOutline() {
    }

    public static List<double[]> border(Cuboid cuboid) {
        int width = cuboid.maxX() - cuboid.minX() + 1;
        int length = cuboid.maxZ() - cuboid.minZ() + 1;
        int step = Math.max(1, (2 * (width + length)) / MAX_POINTS + 1);
        List<double[]> points = new ArrayList<>();
        double x0 = cuboid.minX();
        double x1 = cuboid.maxX() + 1.0;
        double z0 = cuboid.minZ();
        double z1 = cuboid.maxZ() + 1.0;
        for (double x = x0; x <= x1; x += step) {
            points.add(new double[] {x, z0});
            points.add(new double[] {x, z1});
        }
        for (double z = z0 + step; z < z1; z += step) {
            points.add(new double[] {x0, z});
            points.add(new double[] {x1, z});
        }
        return points;
    }

    public static Particle particle(String name, Particle fallback) {
        try {
            Particle particle = Particle.valueOf(name == null ? "" : name.trim().toUpperCase(Locale.ROOT));
            return particle.getDataType() == Void.class ? particle : fallback;
        } catch (IllegalArgumentException unknown) {
            return fallback;
        }
    }

    public static void show(ZellysGuard plugin, Player player, Cuboid cuboid, int seconds, String particleName) {
        Particle particle = particle(particleName, Particle.FLAME);
        List<double[]> points = border(cuboid);
        for (int second = 0; second < Math.max(1, seconds); second++) {
            ThreadRouter.entityLater(plugin, player, 1L + second * 20L, () -> {
                if (!player.isOnline() || !player.getWorld().equals(cuboid.world())) {
                    return;
                }
                double y = player.getLocation().getY() + 0.5;
                for (double[] point : points) {
                    player.spawnParticle(particle, new Location(cuboid.world(), point[0], y, point[1]), 1, 0, 0, 0, 0);
                }
            });
        }
    }
}
