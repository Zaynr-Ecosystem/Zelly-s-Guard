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
package dev.zellys.guard.blacklist;

import dev.zellys.guard.text.Messages;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.command.Subcommand;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.dialog.DialogOrigin;
import dev.zellys.guard.menu.MenuOpener;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class BlacklistCommand implements Subcommand {
    private final ZellysGuard plugin;
    public BlacklistCommand(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    private BlacklistModule module() {
        return plugin == null || plugin.modules() == null || !plugin.modules().isEnabled("blacklist") ? null
                : plugin.modules().get("blacklist").filter(BlacklistModule.class::isInstance).map(BlacklistModule.class::cast).orElse(null);
    }

    @Override
    public String name() {
        return "blacklist";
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
        if ((args.length == 0 || "menu".equalsIgnoreCase(args[0])) && sender instanceof Player player) {
            MenuOpener.openBlacklistMenu(plugin, player, DialogOrigin.NONE);
            return;
        }
        BlacklistModule module = module();
        if (module == null) {
            Messages.send(sender, plugin.translator(), TranslationKey.BLACKLIST_UNAVAILABLE);
            return;
        }
        String sub = args.length == 0 ? "list" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "list" -> Messages.send(sender, plugin.translator(), TranslationKey.BLACKLIST_LIST,
                    module.schema().deniedBlocks.isEmpty() ? plugin.translator().get(TranslationKey.CMD_NONE)
                            : String.join(", ", module.schema().deniedBlocks));
            case "add", "remove" -> {
                if (args.length < 2) {
                    Messages.send(sender, plugin.translator(), TranslationKey.CMD_USAGE, "/zg blacklist " + sub + " <material>");
                    return;
                }
                Material material = Material.matchMaterial(args[1]);
                if (material == null) {
                    Messages.send(sender, plugin.translator(), TranslationKey.BLACKLIST_INVALID, args[1]);
                    return;
                }
                boolean changed = "add".equals(sub) ? module.add(material) : module.remove(material);
                TranslationKey key = !changed
                        ? ("add".equals(sub) ? TranslationKey.BLACKLIST_ALREADY : TranslationKey.BLACKLIST_NOT_LISTED)
                        : ("add".equals(sub) ? TranslationKey.BLACKLIST_ADDED : TranslationKey.BLACKLIST_REMOVED);
                Messages.send(sender, plugin.translator(), key, material.name());
            }
            default -> Messages.send(sender, plugin.translator(), TranslationKey.CMD_USAGE, "/zg blacklist <list|add|remove|menu>");
        }
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            return List.of("add", "list", "menu", "remove").stream().filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        BlacklistModule module = module();
        if (args.length == 2 && "remove".equalsIgnoreCase(args[0]) && module != null) {
            String prefix = args[1].toUpperCase(Locale.ROOT);
            return module.schema().deniedBlocks.stream().filter(s -> s.toUpperCase(Locale.ROOT).startsWith(prefix)).toList();
        }
        if (args.length == 2 && "add".equalsIgnoreCase(args[0]) && args[1].length() >= 2) {
            String prefix = args[1].toUpperCase(Locale.ROOT);
            List<String> matches = new ArrayList<>();
            Arrays.stream(Material.values()).filter(m -> !m.isLegacy() && m.name().startsWith(prefix)).limit(30)
                    .forEach(m -> matches.add(m.name()));
            return matches;
        }
        return List.of();
    }
}
