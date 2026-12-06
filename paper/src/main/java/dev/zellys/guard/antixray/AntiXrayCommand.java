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
package dev.zellys.guard.antixray;

import dev.zellys.guard.text.Messages;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.command.Subcommand;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.dialog.DialogOrigin;
import dev.zellys.guard.menu.MenuOpener;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class AntiXrayCommand implements Subcommand {
    private final ZellysGuard plugin;
    public AntiXrayCommand(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    static AntiXrayModule module(ZellysGuard plugin) {
        return plugin == null || plugin.modules() == null || !plugin.modules().isEnabled("antixray") ? null
                : plugin.modules().get("antixray").filter(AntiXrayModule.class::isInstance).map(AntiXrayModule.class::cast).orElse(null);
    }

    @Override
    public String name() {
        return "antixray";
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
            MenuOpener.openAntiXrayMenu(plugin, player, DialogOrigin.NONE);
            return;
        }
        AntiXrayModule module = module(plugin);
        if (module == null) {
            Messages.send(sender, plugin.translator(), TranslationKey.ANTIXRAY_UNAVAILABLE);
            return;
        }
        String sub = args.length == 0 ? "reports" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "reports", "report" -> reportLines(plugin, module).forEach(line -> sender.sendMessage(Messages.prefixed(Component.text(line, Messages.color(Messages.Tone.INFO)))));
            case "check", "reset" -> {
                if (args.length < 2) {
                    Messages.send(sender, plugin.translator(), TranslationKey.CMD_USAGE, "/zg antixray " + sub + " <player>");
                    return;
                }
                UUID target = module.model().find(args[1]);
                if (target == null) {
                    Messages.send(sender, plugin.translator(), TranslationKey.ANTIXRAY_NO_DATA);
                    return;
                }
                if ("reset".equals(sub)) {
                    module.model().reset(target);
                    Messages.send(sender, plugin.translator(), TranslationKey.ANTIXRAY_RESET, args[1]);
                    return;
                }
                SuspicionModel.Stats stats = module.model().stats(target, System.currentTimeMillis(), module.windowMillis());
                sender.sendMessage(Messages.prefixed(Component.text(line(plugin, stats), Messages.color(Messages.Tone.INFO))));
            }
            default -> Messages.send(sender, plugin.translator(), TranslationKey.CMD_USAGE, "/zg antixray <reports|check|reset|menu>");
        }
    }

    public static List<String> reportLines(ZellysGuard plugin, AntiXrayModule module) {
        List<SuspicionModel.Stats> report = module.model().report(System.currentTimeMillis(), module.windowMillis());
        if (report.isEmpty()) {
            return List.of(plugin.translator().get(TranslationKey.ANTIXRAY_REPORT_EMPTY));
        }
        java.util.ArrayList<String> lines = new java.util.ArrayList<>();
        lines.add(plugin.translator().get(TranslationKey.ANTIXRAY_REPORT_HEADER, module.windowMillis() / 60_000L));
        report.stream().limit(10).forEach(stats -> lines.add(line(plugin, stats)));
        return lines;
    }

    static String line(ZellysGuard plugin, SuspicionModel.Stats stats) {
        return plugin.translator().get(TranslationKey.ANTIXRAY_REPORT_LINE, stats.name(), stats.veins(), stats.stone(), stats.score());
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            return List.of("check", "menu", "reports", "reset").stream().filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        AntiXrayModule module = module(plugin);
        if (args.length == 2 && module != null && ("check".equalsIgnoreCase(args[0]) || "reset".equalsIgnoreCase(args[0]))) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return module.model().report(System.currentTimeMillis(), module.windowMillis()).stream()
                    .map(SuspicionModel.Stats::name).filter(n -> n.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
        }
        return List.of();
    }
}
