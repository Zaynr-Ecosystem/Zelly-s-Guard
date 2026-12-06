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

import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.command.Subcommand;
import java.util.List;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class BlockProtCommand implements Subcommand {
    private final ZellysGuard plugin;

    public BlockProtCommand(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    @Override
    public String name() {
        return "blockprot";
    }

    @Override
    public List<String> aliases() {
        return List.of();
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
        if (!(sender instanceof Player player)) {
            return;
        }
        BlockProtLink link = BlockProtLink.of(plugin);
        if (args.length > 0 && "admin".equalsIgnoreCase(args[0]) && Permissions.ADMIN_T1.has(player, plugin)) {
            link.openAdminMenu(player);
            return;
        }
        link.openUserMenu(player);
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        if (args.length == 1 && sender instanceof Player player && Permissions.ADMIN_T1.has(player, plugin)) {
            return "admin".startsWith(args[0].toLowerCase()) ? List.of("admin") : List.of();
        }
        return List.of();
    }
}
