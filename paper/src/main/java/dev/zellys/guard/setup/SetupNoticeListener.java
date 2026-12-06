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
package dev.zellys.guard.setup;

import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.dialog.DialogActionGuard;
import dev.zellys.guard.dialog.DialogState;
import dev.zellys.guard.dialog.impl.ModDialogBridge;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class SetupNoticeListener implements Listener {
    private final ZellysGuard plugin;

    public SetupNoticeListener(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (!SetupNotice.pending() || !Permissions.ADMIN.has(event.getPlayer(), plugin)) {
            return;
        }
        if (plugin.getServer().getPluginManager().isPluginEnabled("ZellysNexus")) {
            return;
        }
        if (SetupNotice.seen(plugin, "admin")) {
            return;
        }
        SetupNotice.markSeen(plugin, "admin");
        SetupNotice.sendGuide(event.getPlayer(), plugin.translator());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (event == null || event.getPlayer() == null) {
            return;
        }
        Player player = event.getPlayer();
        DialogState.clear(player);
        if (player.getUniqueId() != null) {
            ModDialogBridge.onClose(player.getUniqueId());
            DialogActionGuard.clearPlayer(player.getUniqueId());
        }
    }
}
