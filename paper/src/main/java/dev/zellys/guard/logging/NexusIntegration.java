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
package dev.zellys.guard.logging;

import dev.zellys.guard.text.Messages;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.nexus.api.NexusApi;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public class NexusIntegration {
    private final ZellysGuard plugin;

    public NexusIntegration(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    public void openInventoryRollback(Player viewer, Player target) {
        NexusApi api = Bukkit.getServicesManager().load(NexusApi.class);
        if (api != null) {
            api.openInventoryRollback(viewer, target.getUniqueId());
            Messages.send(viewer, plugin.translator(), TranslationKey.LINK_NEXUS_OPENED);
        }
    }
}
