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
package dev.zellys.guard.combat;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.module.GuardModule;
import org.bukkit.Bukkit;
import org.bukkit.event.HandlerList;

public class CombatModule implements GuardModule {
    private final ZellysGuard plugin;
    private final CombatManager manager;
    private final CombatListener listener;

    public CombatModule(ZellysGuard plugin) {
        this.plugin = plugin;
        this.manager = new CombatManager();
        this.listener = new CombatListener(plugin, this.manager);
    }

    @Override
    public String id() {
        return "combat";
    }

    @Override
    public void enable() {
        if (plugin != null) {
            Bukkit.getPluginManager().registerEvents(listener, plugin);
        }
    }

    @Override
    public void disable() {
        HandlerList.unregisterAll(listener);
    }

    @Override
    public void reload() {
        manager.pruneExpired();
    }

    public CombatManager manager() {
        return manager;
    }
}
