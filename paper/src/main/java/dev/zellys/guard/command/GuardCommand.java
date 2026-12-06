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
import dev.zellys.guard.antixray.AntiXrayCommand;
import dev.zellys.guard.blacklist.BlacklistCommand;
import dev.zellys.guard.link.BlockProtCommand;
import dev.zellys.guard.link.NexusLink;
import dev.zellys.guard.logging.LogCommand;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import dev.zellys.guard.menu.MenuOpener;

public class GuardCommand implements BasicCommand {
    private final ZellysGuard plugin;
    private final Map<String, Subcommand> subcommands = new LinkedHashMap<>();

    public GuardCommand(ZellysGuard plugin) {
        this.plugin = plugin;
        HelpCommand help = new HelpCommand(plugin);
        help.setGuardCommand(this);
        register(new UserCommand(plugin));
        register(new AdminCommand(plugin));
        register(new ConfigCommand(plugin));
        register(help);
        register(new ReloadCommand(plugin));
        register(new AboutCommand(plugin));
        register(new ModulesCommand(plugin));
        register(new LangCommand(plugin));
        if (plugin != null && plugin.guardConfig() != null && plugin.guardConfig().pranksEnabled()) {
            register(new PrankCommand(plugin));
        }
        register(new RecommendedCommand(plugin));
        register(new BlockProtCommand(plugin));
        register(new BlacklistCommand(plugin));
        register(new AntiXrayCommand(plugin));
        register(new dev.zellys.guard.migration.ImportCommand(plugin));
        register(new LogCommand(plugin));
        register(new IntegrationsCommand(plugin));
        register(new MessagesCommand(plugin));
        register(new WorldsCommand(plugin));
        register(new DataCommand(plugin));
        register(new MyDataCommand(plugin));
    }

    public void register(Subcommand sub) {
        subcommands.put(sub.name().toLowerCase(), sub);
    }

    public void unregister(Subcommand sub) {
        if (sub == null) return;
        subcommands.remove(sub.name().toLowerCase());
    }

    public void unregister(String name) {
        if (name == null) return;
        subcommands.remove(name.toLowerCase());
    }

    public Map<String, Subcommand> subcommands() {
        return Collections.unmodifiableMap(subcommands);
    }

    @Override
    public void execute(CommandSourceStack source, String[] args) {
        if (source.getSender() instanceof org.bukkit.entity.Player player) {
            dev.zellys.guard.dialog.DialogNavigation.forget(player);
        }
        onCommand(source.getSender(), args);
    }

    public void onCommand(CommandSender sender, String[] args) {
        if (sender instanceof Player player && NexusLink.shouldSkipAuth(player)) {
            NexusLink.notifyAuthRequired(plugin, player);
            return;
        }
        if (args.length == 0) {
            if (sender instanceof Player player) {
                if (!Permissions.USER.has(player, plugin)) {
                    Messages.send(sender, plugin.translator(), TranslationKey.CMD_NO_PERMISSION);
                    return;
                }
                Subcommand bareHelp = subcommands.get("help");
                if (plugin.guardConfig() != null && !plugin.guardConfig().useMenus() && bareHelp != null) {
                    bareHelp.run(sender, new String[0]);
                } else {
                    MenuOpener.openUserMenu(plugin, player);
                }
                return;
            }
            Subcommand helpSub = subcommands.get("help");
            if (helpSub != null) {
                helpSub.run(sender, new String[0]);
                return;
            }
        }
        if (args.length >= 1 && args[0].equalsIgnoreCase("help")) {
            Subcommand helpSub = subcommands.get("help");
            if (helpSub != null) {
                helpSub.run(sender, new String[0]);
                return;
            }
        }
        if (args.length >= 1 && args[0].equalsIgnoreCase("menu")) {
            if (sender instanceof Player player) {
                if (!Permissions.USER.has(player, plugin)) {
                    Messages.send(sender, plugin.translator(), TranslationKey.CMD_NO_PERMISSION);
                    return;
                }
                MenuOpener.openUserMenu(plugin, player);
            } else {
                Messages.send(sender, plugin.translator(), TranslationKey.CMD_USAGE, "/zg <subcommand>");
            }
            return;
        }

        String subName = args[0].toLowerCase();
        // Merged commands keep working: /zg info is /zg about, /zg settings is /zg config.
        subName = switch (subName) {
            case "info" -> "about";
            case "settings" -> "config";
            default -> subName;
        };
        Subcommand sub = subcommands.get(subName);
        if (sub == null && (subName.equals("lock") || subName.equals("locks"))) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_LOCK_MOVED);
            return;
        }
        if (sub == null) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_UNKNOWN);
            return;
        }

        if (sub.permission() != null && !sub.permission().has(sender, plugin)) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_NO_PERMISSION);
            return;
        }

        if (args.length == 2 && "help".equalsIgnoreCase(args[1]) && !ownHelp(sub) && subcommands.get("help") != null) {
            subcommands.get("help").run(sender, new String[]{sub.name()});
            return;
        }

        if (sub.playerOnly() && !(sender instanceof Player)) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_PLAYERS_ONLY);
            return;
        }

        String[] subArgs = Arrays.copyOfRange(args, 1, args.length);
        sub.run(sender, subArgs);
    }

    @Override
    public boolean canUse(CommandSender sender) {
        return Permissions.USER.has(sender, plugin) || Permissions.ADMIN.has(sender, plugin);
    }

    @Override
    public Collection<String> suggest(CommandSourceStack source, String[] args) {
        return complete(source.getSender(), args);
    }

    public List<String> complete(CommandSender sender, String[] args) {
        if (sender instanceof Player player && NexusLink.shouldSkipAuth(player)) {
            return List.of();
        }
        if (args.length == 0) {
            return visibleSubcommandNames(sender);
        }
        if (args.length == 1) {
            String prefix = args[0].toLowerCase();
            return visibleSubcommandNames(sender).stream()
                .filter(name -> name.startsWith(prefix))
                .toList();
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("menu")) {
            return List.of();
        }

        String subName = args[0].toLowerCase();
        Subcommand sub = subcommands.get(subName);
        if (sub == null) {
            return List.of();
        }
        if (sub.permission() != null && !sub.permission().has(sender, plugin)) {
            return List.of();
        }

        String[] subArgs = Arrays.copyOfRange(args, 1, args.length);
        List<String> out = sub.complete(sender, subArgs);
        if (args.length == 2 && !ownHelp(sub) && "help".startsWith(args[1].toLowerCase()) && !out.contains("help")) {
            out = new ArrayList<>(out);
            out.add("help");
        }
        return out;
    }

    static boolean ownHelp(Subcommand sub) {
        return sub.name().equals("claim") || sub.name().equals("help");
    }

    private List<String> visibleSubcommandNames(CommandSender sender) {
        List<String> names = new ArrayList<>();
        if (sender instanceof Player player && Permissions.USER.has(player, plugin)) {
            names.add("menu");
        }
        for (Map.Entry<String, Subcommand> entry : subcommands.entrySet()) {
            if (entry.getKey().equals(entry.getValue().name()) && !"user".equals(entry.getKey())) {
                Subcommand sub = entry.getValue();
                if (sub.permission() == null || sub.permission().has(sender, plugin)) {
                    names.add(sub.name());
                }
            }
        }
        return names;
    }
}
