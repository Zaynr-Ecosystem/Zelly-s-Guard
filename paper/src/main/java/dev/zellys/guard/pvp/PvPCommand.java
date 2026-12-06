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

import dev.zellys.guard.text.Messages;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.command.Subcommand;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.dialog.DialogOrigin;
import dev.zellys.guard.menu.MenuOpener;
import java.util.List;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class PvPCommand implements Subcommand {
    private final ZellysGuard plugin;
    private final PvPManager manager;

    public PvPCommand(ZellysGuard plugin, PvPManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    @Override
    public String name() {
        return "pvp";
    }

    @Override
    public Permissions permission() {
        return Permissions.USER;
    }

    @Override
    public boolean playerOnly() {
        return true;
    }

    @Override
    public void run(CommandSender sender, String[] args) {
        Player player = (Player) sender;
        if (args.length == 0) {
            MenuOpener.openCombatMenu(plugin, player, DialogOrigin.NONE);
            return;
        }
        if ("toggle".equalsIgnoreCase(args[0])) {
            handleToggle(player, null);
            return;
        }
        if ("on".equalsIgnoreCase(args[0]) || "off".equalsIgnoreCase(args[0])) {
            handleToggle(player, "on".equalsIgnoreCase(args[0]));
            return;
        }
        if ("status".equalsIgnoreCase(args[0])) {
            TranslationKey state = manager.isPvPEnabled(player.getUniqueId()) ? TranslationKey.STATE_ENABLED : TranslationKey.STATE_DISABLED;
            Messages.send(player, plugin.translator(), TranslationKey.PVP_STATUS, plugin.translator().get(state));
            return;
        }
        if ("menu".equalsIgnoreCase(args[0])) {
            MenuOpener.openCombatMenu(plugin, player, DialogOrigin.NONE);
            return;
        }
        if ("newbie".equalsIgnoreCase(args[0])) {
            int minutes = plugin.guardConfig() == null ? 0 : plugin.guardConfig().pvpNewbieProtectionMinutes();
            long left = manager.newbieMinutesLeft(player, minutes);
            if (args.length > 1 && "off".equalsIgnoreCase(args[1]) && left > 0) {
                manager.endNewbieProtection(player);
                Messages.send(player, plugin.translator(), TranslationKey.PVP_NEWBIE_ENDED);
                return;
            }
            if (left > 0) {
                Messages.send(player, plugin.translator(), TranslationKey.PVP_NEWBIE_LEFT, left);
            } else {
                Messages.send(player, plugin.translator(), TranslationKey.PVP_NEWBIE_NONE);
            }
            return;
        }

        Messages.send(player, plugin.translator(), TranslationKey.CMD_UNKNOWN);
    }

    private void handleToggle(Player player, Boolean desiredState) {
        if (desiredState != null && manager.isPvPEnabled(player.getUniqueId()) == desiredState) {
            TranslationKey key = desiredState ? TranslationKey.PVP_TOGGLED_ON : TranslationKey.PVP_TOGGLED_OFF;
            Messages.send(player, plugin.translator(), key);
            return;
        }
        int cooldown = plugin.guardConfig() != null ? plugin.guardConfig().pvpToggleCooldownSeconds() : 0;
        if (!player.hasPermission(Permissions.BYPASS.node())) {
            long remaining = manager.remainingCooldownSeconds(player.getUniqueId(), cooldown);
            if (remaining > 0L) {
                Messages.send(player, plugin.translator(), TranslationKey.PVP_COOLDOWN, remaining);
                return;
            }
        }
        boolean enabled = manager.togglePvP(player.getUniqueId());
        manager.recordToggle(player.getUniqueId());
        manager.remember(player);
        TranslationKey key = enabled ? TranslationKey.PVP_TOGGLED_ON : TranslationKey.PVP_TOGGLED_OFF;
        Messages.send(player, plugin.translator(), key);
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            return List.of("toggle", "menu", "newbie", "on", "off", "status").stream().filter(s -> s.startsWith(args[0].toLowerCase())).toList();
        }
        if (args.length == 2 && "newbie".equalsIgnoreCase(args[0])) {
            return "off".startsWith(args[1].toLowerCase()) ? List.of("off") : List.of();
        }
        return List.of();
    }
}