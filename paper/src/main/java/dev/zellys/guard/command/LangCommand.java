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
import dev.zellys.guard.dialog.LanguageMenuDialog;
import dev.zellys.guard.link.NexusLink;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class LangCommand implements Subcommand {
    private static final List<String> SUPPORTED = List.of("en", "es");
    private final ZellysGuard plugin;

    public LangCommand(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    @Override
    public String name() {
        return "lang";
    }

    @Override
    public Permissions permission() {
        return Permissions.ADMIN;
    }

    @Override
    public boolean playerOnly() {
        return false;
    }

    @Override
    public void run(CommandSender sender, String[] args) {
        if (sender instanceof Player player && NexusLink.shouldSkipAuth(player)) {
            return;
        }
        if (args.length == 0 || "menu".equalsIgnoreCase(args[0])) {
            if (sender instanceof Player player) {
                LanguageMenuDialog.show(plugin, player, DialogOrigin.NONE);
                return;
            }
            Messages.send(sender, plugin.translator(), TranslationKey.LANG_ACTIVE, plugin.translator().language());
            return;
        }
        String requested = args[0].toLowerCase(Locale.ROOT);
        if (!SUPPORTED.contains(requested)) {
            Messages.send(sender, plugin.translator(), TranslationKey.LANG_INVALID, args[0]);
            return;
        }
        LanguageMenuDialog.select(plugin, sender, requested);
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return List.of("en", "es", "menu").stream().filter(s -> s.startsWith(prefix)).toList();
        }
        return List.of();
    }
}
