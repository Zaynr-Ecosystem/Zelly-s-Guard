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
package dev.zellys.guard.command;

import dev.zellys.guard.text.Messages;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.dialog.DialogOrigin;
import dev.zellys.guard.dialog.PrankDialog;
import dev.zellys.guard.thread.ThreadRouter;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class PrankCommand implements Subcommand {

    private final ZellysGuard plugin;

    public PrankCommand(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    @Override
    public String name() {
        return "prank";
    }

    @Override
    public Permissions permission() {
        return Permissions.ADMIN_T1;
    }

    @Override
    public boolean playerOnly() {
        return false;
    }

    @Override
    public void run(CommandSender sender, String[] args) {
        if (args.length == 0) {
            if (sender instanceof Player player) {
                PrankDialog.show(plugin, player, DialogOrigin.NONE);
                return;
            }
            Messages.send(sender, plugin.translator(), TranslationKey.PRANK_USAGE);
            return;
        }

        if (args.length == 1 && args[0].equalsIgnoreCase("menu")) {
            if (sender instanceof Player player) {
                PrankDialog.show(plugin, player, DialogOrigin.NONE);
                return;
            }
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_PLAYERS_ONLY);
            return;
        }

        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            Messages.send(sender, plugin.translator(), TranslationKey.PRANK_PLAYER_OFFLINE);
            return;
        }

        if (args.length == 1) {
            if (sender instanceof Player player) {
                PrankDialog.showForTarget(plugin, player, target, DialogOrigin.NONE);
                return;
            }
            Messages.send(sender, plugin.translator(), TranslationKey.PRANK_USAGE);
            return;
        }

        String level = args[1];
        TranslationKey key = resolveKey(level);
        if (key == null) {
            Messages.send(sender, plugin.translator(), TranslationKey.PRANK_INVALID_LEVEL);
            return;
        }

        if (plugin.worldProfileService() != null && !plugin.worldProfileService().pranksAllowed(target.getWorld().getName())) {
            Messages.send(sender, plugin.translator(), TranslationKey.WORLDS_PRANKS_BLOCKED);
            return;
        }

        ThreadRouter.owner(plugin, target, () -> {
            Messages.send(target, plugin.translator(), key);
        });

        Messages.send(sender, plugin.translator(), TranslationKey.PRANK_EXECUTED, target.getName(), level);
    }

    private TranslationKey resolveKey(String level) {
        return switch (level) {
            case "1" -> TranslationKey.PRANK_LEVEL1;
            case "2" -> TranslationKey.PRANK_LEVEL2;
            case "3" -> TranslationKey.PRANK_LEVEL3;
            case "4" -> TranslationKey.PRANK_LEVEL4;
            case "5" -> TranslationKey.PRANK_LEVEL5;
            case "5.5", "6" -> TranslationKey.PRANK_LEVEL6;
            default -> null;
        };
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase();
            List<String> list = new ArrayList<>();
            if (Bukkit.getServer() != null) {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (p.getName().toLowerCase().startsWith(prefix)) {
                        list.add(p.getName());
                    }
                }
            }
            if ("menu".startsWith(prefix)) {
                list.add("menu");
            }
            return list;
        }
        if (args.length == 2) {
            String prefix = args[1].toLowerCase();
            if (args[0].equalsIgnoreCase("menu")) {
                return List.of();
            }
            return List.of("1", "2", "3", "4", "5", "5.5", "6").stream()
                .filter(s -> s.startsWith(prefix))
                .toList();
        }
        return List.of();
    }
}