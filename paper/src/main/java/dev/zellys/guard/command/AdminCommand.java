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

import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.menu.MenuOpener;
import java.util.List;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class AdminCommand implements Subcommand {
    private final ZellysGuard plugin;

    public AdminCommand(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    @Override
    public String name() {
        return "admin";
    }

    @Override
    public List<String> aliases() {
        return List.of();
    }

    @Override
    public Permissions permission() {
        return Permissions.ADMIN;
    }

    @Override
    public boolean playerOnly() {
        return true;
    }

    @Override
    public void run(CommandSender sender, String[] args) {
        Player player = (Player) sender;
        MenuOpener.openAdminMenu(plugin, player);
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        return List.of();
    }
}
