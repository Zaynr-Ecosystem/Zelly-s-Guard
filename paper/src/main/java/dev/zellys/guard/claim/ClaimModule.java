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
import dev.zellys.guard.module.GuardModule;
import dev.zellys.guard.region.RegionsModule;
import org.bukkit.Bukkit;
import org.bukkit.event.HandlerList;

public class ClaimModule implements GuardModule {
    private final ZellysGuard plugin;
    private final RegionsModule regions;
    private final ClaimVisualizer visualizer;
    private ClaimTool tool;
    private ClaimCommand command;
    private ClaimBlocks blocks;
    private ClaimMapMarkers markers;
    private ClaimNames names;
    private ClaimExpiry expiry;

    public ClaimModule(ZellysGuard plugin, RegionsModule regions) {
        this.plugin = plugin;
        this.regions = regions;
        this.visualizer = new ClaimVisualizer(() -> plugin.guardConfig() == null ? "HAPPY_VILLAGER" : plugin.guardConfig().claimsSelectionParticle(),
            () -> ClaimTool.resolveToolMaterial(plugin));
    }

    public static ClaimBlocks blocks(ZellysGuard plugin) {
        if (plugin == null || plugin.modules() == null) {
            return null;
        }
        return plugin.modules().get("claims")
                .filter(ClaimModule.class::isInstance)
                .map(m -> ((ClaimModule) m).blocks)
                .orElse(null);
    }

    public static ClaimModule of(ZellysGuard plugin) {
        if (plugin == null || plugin.modules() == null) {
            return null;
        }
        return plugin.modules().get("claims").filter(ClaimModule.class::isInstance).map(ClaimModule.class::cast).orElse(null);
    }

    public static ClaimNames names(ZellysGuard plugin) {
        ClaimModule module = of(plugin);
        return module == null ? null : module.names;
    }

    public ClaimVisualizer visualizer() {
        return visualizer;
    }

    public ClaimTool tool() {
        return tool;
    }

    public RegionsModule regions() {
        return regions;
    }

    @Override
    public String id() {
        return "claims";
    }

    @Override
    public void enable() {
        this.tool = new ClaimTool(plugin, regions.manager(), regions.store(), this.visualizer);
        this.command = new ClaimCommand(plugin, regions.manager(), regions.store());
        this.blocks = new ClaimBlocks(plugin, plugin.database());
        try {
            blocks.start();
        } catch (java.sql.SQLException e) {
            throw new IllegalStateException(e);
        }
        this.names = new ClaimNames(plugin.database());
        try {
            names.load();
        } catch (java.sql.SQLException e) {
            throw new IllegalStateException(e);
        }
        this.expiry = new ClaimExpiry(plugin, regions.manager(), regions.store());
        expiry.start();
        this.markers = new ClaimMapMarkers(plugin, regions.manager());
        markers.start();
        Bukkit.getPluginManager().registerEvents(visualizer, plugin);
        Bukkit.getPluginManager().registerEvents(tool, plugin);
        if (plugin.guardCommand() != null) {
            plugin.guardCommand().register(command);
        }
    }

    @Override
    public void disable() {
        HandlerList.unregisterAll(visualizer);
        if (blocks != null) {
            blocks.stop();
        }
        if (markers != null) {
            markers.stop();
        }
        if (expiry != null) {
            expiry.stop();
        }
        if (tool == null) {
            return;
        }
        HandlerList.unregisterAll(tool);
        tool.clearSessions();
        visualizer.clearAll();
    }

    public ClaimCommand getCommand() {
        return command;
    }
}
