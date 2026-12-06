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
package dev.zellys.guard.pvp;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.module.GuardModule;
import org.bukkit.event.HandlerList;

public class PvPModule implements GuardModule {
    private final ZellysGuard plugin;
    private final PvPManager manager;
    private final PvPCommand command;
    private PvPListener listener;

    public PvPModule(ZellysGuard plugin) {
        this.plugin = plugin;
        this.manager = new PvPManager();
        this.command = new PvPCommand(plugin, manager);
    }

    @Override
    public String id() {
        return "pvp";
    }

    @Override
    public void enable() {
        applyConfig();
        if (plugin.guardCommand() != null) {
            plugin.guardCommand().register(command);
        }
        if (plugin.getServer() != null && plugin.getServer().getPluginManager() != null) {
            listener = new PvPListener(plugin, manager);
            plugin.getServer().getPluginManager().registerEvents(listener, plugin);
        }
    }

    @Override
    public void disable() {
        if (listener != null) {
            HandlerList.unregisterAll(listener);
            listener = null;
        }
    }

    @Override
    public void reload() {
        applyConfig();
    }

    private void applyConfig() {
        if (plugin != null && plugin.guardConfig() != null) {
            manager.setDefaultEnabled(plugin.guardConfig().pvpDefaultEnabled());
        }
    }

    public PvPManager manager() {
        return manager;
    }
}
