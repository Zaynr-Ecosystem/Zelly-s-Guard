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
package dev.zellys.guard.graves;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.module.GuardModule;
import org.bukkit.Bukkit;
import org.bukkit.event.HandlerList;

public class GravesModule implements GuardModule {
    private final ZellysGuard plugin;
    private final GraveManager manager;
    private final GraveListener listener;
    private final GraveCommand command;
    private io.papermc.paper.threadedregions.scheduler.ScheduledTask sweepTask;

    public GravesModule(ZellysGuard plugin) {
        this.plugin = plugin;
        this.manager = new GraveManager(plugin);
        this.listener = new GraveListener(plugin, this.manager);
        this.command = new GraveCommand(plugin, this.manager);
    }

    @Override
    public String id() {
        return "graves";
    }

    @Override
    public void enable() {
        manager.load();
        sweepTask = dev.zellys.guard.thread.ThreadRouter.asyncRepeating(plugin, 30_000L,
                () -> dev.zellys.guard.thread.ThreadRouter.global(plugin, manager::sweep));
        Bukkit.getPluginManager().registerEvents(listener, plugin);
        if (plugin.guardCommand() != null) {
            plugin.guardCommand().register(command);
        }
    }

    @Override
    public void disable() {
        HandlerList.unregisterAll(listener);
        if (sweepTask != null) {
            sweepTask.cancel();
            sweepTask = null;
        }
        manager.saveNow();
    }

    public GraveManager manager() {
        return manager;
    }
}
