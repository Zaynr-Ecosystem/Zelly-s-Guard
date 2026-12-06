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
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.config.ConfigFiles;
import dev.zellys.guard.dialog.ConfigEditorDialog;
import dev.zellys.guard.dialog.DialogBridgeFactory;
import dev.zellys.guard.dialog.DialogOrigin;
import dev.zellys.guard.text.Messages;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class ConfigCommand implements Subcommand {
    private final ZellysGuard plugin;

    public ConfigCommand(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    @Override
    public String name() {
        return "config";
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
        if (args.length > 0 && args[0].equalsIgnoreCase("search")) {
            search(sender, String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)).trim());
            return;
        }
        if (args.length > 0 && ConfigCli.VERBS.contains(args[0].toLowerCase(java.util.Locale.ROOT))) {
            ConfigCli.run(plugin, sender, args);
            return;
        }
        if (!(sender instanceof Player player)) {
            Messages.send(sender, plugin.translator(), TranslationKey.CONFIG_CLI_USAGE);
            return;
        }
        if (args.length > 0) {
            String module = args[0].toLowerCase(java.util.Locale.ROOT);
            if (!module.equals("core") && !dev.zellys.guard.config.ConfigFiles.MODULES.contains(module)) {
                Messages.send(player, plugin.translator(), TranslationKey.CONFIG_CLI_UNKNOWN_MODULE, args[0]);
                return;
            }
            ConfigEditorDialog.showModule(plugin, player, module, DialogOrigin.NONE);
        } else {
            ConfigEditorDialog.show(plugin, player, DialogOrigin.NONE);
        }
    }

    /** The results screen for players with dialogs; "module.key = value" lines for the console and other clients. */
    private void search(CommandSender sender, String query) {
        if (query.isEmpty()) {
            Messages.send(sender, plugin.translator(), TranslationKey.DIALOG_SEARCH_USAGE);
            return;
        }
        if (sender instanceof Player player && DialogBridgeFactory.getBridge(plugin, player) != null) {
            ConfigEditorDialog.showSearch(plugin, player, query, 0, DialogOrigin.NONE);
            return;
        }
        var found = ConfigEditorDialog.searchValues(plugin, query);
        if (found.isEmpty()) {
            Messages.send(sender, plugin.translator(), TranslationKey.DIALOG_SEARCH_EMPTY);
            return;
        }
        Messages.send(sender, plugin.translator(), TranslationKey.DIALOG_SEARCH_COUNT, found.size(), query);
        for (var entry : found) {
            Messages.send(sender, plugin.translator(), TranslationKey.DIALOG_SEARCH_CONSOLE, entry.getKey(), entry.getValue());
        }
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        if (plugin != null && args.length == 2 && args[0].equalsIgnoreCase("search")) {
            String typed = args[1].toLowerCase(java.util.Locale.ROOT);
            return ConfigEditorDialog.options(plugin, new java.util.HashMap<>()).stream()
                    .map(option -> option.key())
                    .filter(key -> key.toLowerCase(java.util.Locale.ROOT).contains(typed))
                    .distinct().sorted().toList();
        }
        if (plugin != null && args.length >= 2 && ConfigCli.VERBS.contains(args[0].toLowerCase(java.util.Locale.ROOT))) {
            return ConfigCli.complete(plugin, args);
        }
        if (args.length == 1) {
            List<String> list = new ArrayList<>(ConfigCli.VERBS);
            list.add("core");
            list.add("search");
            list.addAll(ConfigFiles.MODULES);
            String lower = args[0].toLowerCase();
            return list.stream().filter(s -> s.startsWith(lower)).sorted().toList();
        }
        return List.of();
    }
}
