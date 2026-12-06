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

import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.text.ConsoleLines;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.region.Cuboid;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionManager;
import dev.zellys.guard.thread.ThreadRouter;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;

public final class ClaimMapMarkers {
    interface Layer {
        void update(List<Region> claims);

        void clear();
    }

    private final ZellysGuard plugin;
    private final RegionManager manager;
    private final List<Layer> layers = new ArrayList<>();
    private ScheduledTask task;

    public ClaimMapMarkers(ZellysGuard plugin, RegionManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    public void start() {
        if (!plugin.guardConfig().claimsMapMarkersEnabled()) {
            return;
        }
        String label = plugin.guardConfig().claimsMapMarkersLabel();
        int rgb = parseColor(plugin.guardConfig().claimsMapMarkersColor());
        addLayer("BlueMap", () -> new BlueMapLayer(label, rgb));
        addLayer("squaremap", () -> new SquaremapLayer(label, rgb));
        addLayer("dynmap", () -> new DynmapLayer(label, rgb));
        if (layers.isEmpty()) {
            return;
        }
        task = ThreadRouter.asyncRepeating(plugin, 30_000L, () -> ThreadRouter.global(plugin, this::refresh));
        plugin.getServer().getAsyncScheduler().runDelayed(plugin, first -> ThreadRouter.global(plugin, this::refresh),
                5L, java.util.concurrent.TimeUnit.SECONDS);
    }

    private void addLayer(String pluginName, java.util.function.Supplier<Layer> factory) {
        if (!Bukkit.getPluginManager().isPluginEnabled(pluginName)) {
            return;
        }
        try {
            layers.add(factory.get());
            plugin.getLogger().info(ConsoleLines.of(plugin, TranslationKey.CONSOLE_MARKERS_ENABLED, pluginName));
        } catch (LinkageError | RuntimeException incompatible) {
            plugin.getLogger().warning(ConsoleLines.of(plugin, TranslationKey.CONSOLE_MARKERS_UNAVAILABLE, pluginName, incompatible));
        }
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        layers.forEach(Layer::clear);
        layers.clear();
    }

    void refresh() {
        List<Region> claims = claims(manager);
        for (Layer layer : layers) {
            try {
                layer.update(claims);
            } catch (LinkageError | RuntimeException failed) {
                plugin.getLogger().warning(ConsoleLines.of(plugin, TranslationKey.CONSOLE_MARKERS_UPDATE_FAILED, failed));
            }
        }
    }

    static List<Region> claims(RegionManager manager) {
        List<Region> claims = new ArrayList<>();
        for (Region region : manager.all()) {
            if (region.name().startsWith("claim|") && region.shape() instanceof Cuboid) {
                claims.add(region);
            }
        }
        return claims;
    }

    static String ownerName(Region region) {
        String[] parts = region.name().split("[|]");
        return parts.length >= 2 ? parts[1] : region.name();
    }

    static int parseColor(String hex) {
        if (hex != null) {
            String value = hex.trim().startsWith("#") ? hex.trim().substring(1) : hex.trim();
            if (value.matches("[0-9a-fA-F]{6}")) {
                return Integer.parseInt(value, 16);
            }
        }
        return 0xF2D16B;
    }
}
