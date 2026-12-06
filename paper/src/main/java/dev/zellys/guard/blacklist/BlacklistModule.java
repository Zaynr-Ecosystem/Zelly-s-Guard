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
package dev.zellys.guard.blacklist;

import dev.zellys.guard.ZellysGuard;
import org.bukkit.Bukkit;
import org.bukkit.event.HandlerList;

public class BlacklistModule implements dev.zellys.guard.module.GuardModule {
    @Override
    public String id() { return "blacklist"; }
    private final ZellysGuard plugin;
    private final BlacklistListener listener;
    private final BlacklistSchema schema;

    public BlacklistModule(ZellysGuard plugin) {
        this.plugin = plugin;
        this.schema = new BlacklistSchema();
        this.listener = new BlacklistListener(plugin, schema);
    }

    @Override
    public void enable() {
        reload();
        Bukkit.getPluginManager().registerEvents(listener, plugin);
        if (plugin.guardCommand() != null) {
            plugin.guardCommand().register(new BlacklistCommand(plugin));
        }
    }

    @Override
    public void disable() {
        HandlerList.unregisterAll(listener);
    }

    @Override
    public void reload() {
        if (plugin != null && plugin.configFiles() != null) {
            schema.reload(plugin.configFiles().values(BlacklistSchema.FILE));
        }
    }

    public BlacklistSchema schema() {
        return schema;
    }

    public synchronized boolean add(org.bukkit.Material material) {
        if (schema.isDenied(material)) {
            return false;
        }
        java.util.List<String> next = new java.util.ArrayList<>(schema.deniedBlocks);
        next.add(material.name());
        save(next);
        return true;
    }

    public synchronized boolean remove(org.bukkit.Material material) {
        java.util.List<String> next = new java.util.ArrayList<>(schema.deniedBlocks);
        if (!next.removeIf(entry -> material.name().equalsIgnoreCase(entry) || material == org.bukkit.Material.matchMaterial(entry))) {
            return false;
        }
        save(next);
        return true;
    }

    private void save(java.util.List<String> denied) {
        plugin.schema().find(BlacklistSchema.FILE, "denied_blocks")
                .ifPresent(entry -> plugin.configFiles().set(entry, java.util.List.copyOf(denied)));
        schema.deniedBlocks = java.util.List.copyOf(denied);
    }
}
