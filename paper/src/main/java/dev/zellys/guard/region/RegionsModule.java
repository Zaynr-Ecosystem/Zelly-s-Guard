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
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.module.GuardModule;
import java.sql.SQLException;
import org.bukkit.event.HandlerList;

public class RegionsModule implements GuardModule {
    private final ZellysGuard plugin;
    private final RegionManager manager = new RegionManager();
    private RegionStore store;
    private RegionListener listener;

    public RegionsModule(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "regions";
    }

    @Override
    public void enable() {
        store = new RegionStore(plugin.database());
        try {
            int loaded = store.loadInto(manager);
            plugin.getLogger().info(plugin.translator().get(TranslationKey.REGION_LOADED, loaded));
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        manager.setFlagDefaults((key, def) -> plugin.guardConfig() == null ? def : plugin.guardConfig().claimsBool(key, def));
        listener = new RegionListener(manager, plugin::translator,
                () -> plugin.guardConfig() != null && plugin.guardConfig().regionEntryTitles());
        listener.setAnnounceConfig(plugin::guardConfig);
        plugin.getServer().getPluginManager().registerEvents(listener, plugin);
        dev.zellys.guard.link.ClaimLockBridge.start(plugin, manager);
        if (plugin.guardCommand() != null) {
            plugin.guardCommand().register(new RegionCommand(plugin, manager, store));
        }
    }

    @Override
    public void disable() {
        dev.zellys.guard.link.ClaimLockBridge.stop();
        if (listener != null) {
            HandlerList.unregisterAll(listener);
            listener = null;
        }
    }

    public RegionManager manager() {
        return manager;
    }

    public RegionStore store() {
        return store;
    }
}