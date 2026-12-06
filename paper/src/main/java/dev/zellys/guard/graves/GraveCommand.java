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

import dev.zellys.guard.text.Messages;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.command.Subcommand;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.dialog.DialogOrigin;
import dev.zellys.guard.menu.MenuOpener;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class GraveCommand implements Subcommand {
    private final ZellysGuard plugin;
    private final GraveManager manager;

    public GraveCommand(ZellysGuard plugin, GraveManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    @Override
    public String name() {
        return "graves";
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
            MenuOpener.openGravesMenu(plugin, player, DialogOrigin.NONE);
            return;
        }
        if ("menu".equalsIgnoreCase(args[0])) {
            MenuOpener.openGravesMenu(plugin, player, DialogOrigin.NONE);
            return;
        }
        if ("locate".equalsIgnoreCase(args[0])) {
            List<Location> graves = manager.getGraves(player.getUniqueId());
            if (graves.isEmpty()) {
                Messages.send(player, plugin.translator(), TranslationKey.CMD_NONE);
                return;
            }
            Location nearest = graves.get(0);
            String world = nearest.getWorld() != null ? nearest.getWorld().getName() : "world";
            long dist = nearest.getWorld() != null && nearest.getWorld().equals(player.getWorld())
                    ? Math.round(player.getLocation().distance(nearest))
                    : -1;
            String distStr = dist >= 0 ? String.valueOf(dist) : "?";
            Messages.send(player, plugin.translator(), TranslationKey.GRAVE_NEAREST, world, String.valueOf(nearest.getBlockX()), String.valueOf(nearest.getBlockY()), String.valueOf(nearest.getBlockZ()), distStr);
            return;
        }
        if ("list".equalsIgnoreCase(args[0])) {
            List<Location> graves = manager.getGraves(player.getUniqueId());
            Messages.send(player, plugin.translator(), TranslationKey.GRAVE_LIST);
            if (graves.isEmpty()) {
                player.sendMessage(Component.text("  " + plugin.translator().get(TranslationKey.CMD_NONE)));
                return;
            }
            for (Location loc : graves) {
                String world = loc.getWorld() != null ? loc.getWorld().getName() : "world";
                player.sendMessage(Component.text(String.format("  - %s: %d, %d, %d", world, loc.getBlockX(), loc.getBlockY(), loc.getBlockZ())));
            }
            return;
        }

        if ("info".equalsIgnoreCase(args[0])) {
            int activeCount = manager != null ? manager.getGraves(player.getUniqueId()).size() : 0;
            var cfg = plugin.guardConfig();
            int expire = cfg != null ? cfg.graveExpirationMinutes() : 60;
            int xp = cfg != null ? cfg.graveRetainXpPercent() : 80;
            boolean compass = cfg == null || cfg.graveGiveCompass();
            boolean hologram = cfg == null || cfg.graveHologram();
            String on = plugin.translator().get(TranslationKey.STATUS_ON);
            String off = plugin.translator().get(TranslationKey.STATUS_OFF);
            Messages.send(player, plugin.translator(), TranslationKey.GRAVE_INFO,
                    activeCount, expire > 0 ? expire + "m" : plugin.translator().get(TranslationKey.GRAVE_NEVER),
                    xp, compass ? on : off, hologram ? on : off);
            return;
        }

        Messages.send(player, plugin.translator(), TranslationKey.CMD_UNKNOWN);
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            return List.of("info", "list", "locate", "menu").stream().filter(s -> s.startsWith(args[0].toLowerCase())).toList();
        }
        return List.of();
    }
}
