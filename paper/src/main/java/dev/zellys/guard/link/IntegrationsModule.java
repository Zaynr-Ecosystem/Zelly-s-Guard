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
package dev.zellys.guard.link;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.boot.BootReport;
import dev.zellys.guard.module.GuardModule;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.plugin.PluginManager;

public final class IntegrationsModule implements GuardModule {
    private final ZellysGuard plugin;
    private final List<BootReport.Integration> integrations = new ArrayList<>();

    public IntegrationsModule(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "integrations";
    }

    @Override
    public void enable() {
        PluginManager pm = plugin.getServer().getPluginManager();
        boolean nexus = NexusLink.detect(plugin, plugin.translator());
        integrations.add(new BootReport.Integration("ZellysNexus", nexus));

        boolean floodgate = pm.getPlugin("floodgate") != null;
        integrations.add(new BootReport.Integration("floodgate", floodgate));

        boolean papi = pm.getPlugin("PlaceholderAPI") != null;
        integrations.add(new BootReport.Integration("PlaceholderAPI", papi));

        boolean lp = pm.getPlugin("LuckPerms") != null;
        if (lp) {
            LuckPermsHook.init(plugin);
        }
        integrations.add(new BootReport.Integration("LuckPerms", lp));

        org.bukkit.plugin.Plugin bpPlugin = pm.getPlugin("BlockProtReloaded");
        if (bpPlugin == null) {
            bpPlugin = pm.getPlugin("BlockProt");
        }
        boolean bp = bpPlugin != null && bpPlugin.isEnabled();
        integrations.add(new BootReport.Integration("BlockProt Reloaded", bp));
        BlockProtLink.warnIfMenusOff(pm, plugin.translator(), plugin.getLogger());
    }

    public List<BootReport.Integration> integrations() {
        return integrations;
    }
}
