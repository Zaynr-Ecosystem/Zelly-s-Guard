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
package dev.zellys.guard.claim;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.region.Cuboid;
import dev.zellys.guard.region.RegionOutline;
import dev.zellys.guard.thread.ThreadRouter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;

public final class ClaimParticles {
    public record Settings(int seconds, int below, int above, String particle, int step, int refreshTicks, boolean corners) {
        public Settings {
            seconds = Math.max(1, seconds);
            below = Math.max(0, below);
            above = Math.max(0, above);
            step = Math.max(1, step);
            refreshTicks = Math.max(1, refreshTicks);
        }
    }

    private static final Map<UUID, AtomicInteger> RUNS = new ConcurrentHashMap<>();

    private ClaimParticles() {
    }

    public static Settings borders(ZellysGuard plugin) {
        var c = plugin == null ? null : plugin.guardConfig();
        return c == null ? new Settings(15, 5, 10, "END_ROD", 2, 10, true)
                : new Settings(c.claimsInt("borders.duration_seconds", 15), c.claimsInt("borders.below", 5),
                c.claimsInt("borders.above", 10), c.claimsString("borders.particle", "END_ROD"),
                c.claimsInt("borders.step", 2), c.claimsInt("borders.refresh_ticks", 10), true);
    }

    public static Settings locate(ZellysGuard plugin) {
        var c = plugin == null ? null : plugin.guardConfig();
        return c == null ? new Settings(20, 0, 0, "END_ROD", 2, 10, false)
                : new Settings(c.claimsInt("locate.duration_seconds", 20), 0, 0, c.claimsString("locate.particle", "END_ROD"),
                c.claimsInt("locate.step", 2), c.claimsInt("locate.refresh_ticks", 10), c.claimsBool("locate.corners", false));
    }

    public static List<double[]> columns(Cuboid cuboid, int step) {
        List<double[]> points = new ArrayList<>();
        double x0 = cuboid.minX();
        double x1 = cuboid.maxX() + 1.0;
        double z0 = cuboid.minZ();
        double z1 = cuboid.maxZ() + 1.0;
        for (double x = x0; x < x1; x += step) {
            points.add(new double[] {x, z0});
            points.add(new double[] {x, z1});
        }
        for (double z = z0; z < z1; z += step) {
            points.add(new double[] {x0, z});
            points.add(new double[] {x1, z});
        }
        points.add(new double[] {x1, z0});
        points.add(new double[] {x1, z1});
        return points;
    }

    public static void showBorders(ZellysGuard plugin, Player player, Cuboid cuboid, Settings s) {
        List<double[]> points = columns(cuboid, s.step());
        repeat(plugin, player, cuboid.world(), s, () -> {
            double base = player.getLocation().getBlockY();
            Particle particle = RegionOutline.particle(s.particle(), Particle.END_ROD);
            for (double[] p : points) {
                for (double y = base - s.below(); y <= base + s.above(); y += s.step()) {
                    player.spawnParticle(particle, new Location(cuboid.world(), p[0], y, p[1]), 1, 0, 0, 0, 0);
                }
            }
        });
    }

    public static Location centre(Cuboid c) {
        double x = (c.minX() + c.maxX() + 1) / 2.0;
        double z = (c.minZ() + c.maxZ() + 1) / 2.0;
        int y = c.world().getHighestBlockYAt((int) Math.floor(x), (int) Math.floor(z));
        return new Location(c.world(), x, y + 1, z);
    }

    public static void showBeam(ZellysGuard plugin, Player player, Cuboid cuboid, Settings s) {
        Location centre = centre(cuboid);
        List<double[]> beams = new ArrayList<>();
        beams.add(new double[] {centre.getX(), centre.getZ()});
        if (s.corners()) {
            beams.add(new double[] {cuboid.minX() + 0.5, cuboid.minZ() + 0.5});
            beams.add(new double[] {cuboid.maxX() + 0.5, cuboid.minZ() + 0.5});
            beams.add(new double[] {cuboid.minX() + 0.5, cuboid.maxZ() + 0.5});
            beams.add(new double[] {cuboid.maxX() + 0.5, cuboid.maxZ() + 0.5});
        }
        int top = cuboid.world().getMaxHeight();
        repeat(plugin, player, cuboid.world(), s, () -> {
            Particle particle = RegionOutline.particle(s.particle(), Particle.END_ROD);
            for (double[] b : beams) {
                for (double y = centre.getY(); y < top; y += s.step()) {
                    player.spawnParticle(particle, new Location(cuboid.world(), b[0], y, b[1]), 1, 0, 0, 0, 0, null, true);
                }
            }
        });
    }

    private static void repeat(ZellysGuard plugin, Player player, World world, Settings s, Runnable draw) {
        int run = RUNS.computeIfAbsent(player.getUniqueId(), k -> new AtomicInteger()).incrementAndGet();
        int times = Math.max(1, s.seconds() * 20 / s.refreshTicks());
        for (int i = 0; i < times; i++) {
            ThreadRouter.entityLater(plugin, player, 1L + (long) i * s.refreshTicks(), () -> {
                if (player.isOnline() && player.getWorld().equals(world) && RUNS.get(player.getUniqueId()).get() == run) {
                    draw.run();
                }
            });
        }
    }

    public static void stop(Player player) {
        AtomicInteger run = RUNS.get(player.getUniqueId());
        if (run != null) {
            run.incrementAndGet();
        }
    }
}
