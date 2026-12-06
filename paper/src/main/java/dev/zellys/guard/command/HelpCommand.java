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
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;

public class HelpCommand implements Subcommand {
    private final ZellysGuard plugin;
    private GuardCommand guardCommand;

    public HelpCommand(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    public void setGuardCommand(GuardCommand guardCommand) {
        this.guardCommand = guardCommand;
    }

    @Override
    public String name() {
        return "help";
    }

    @Override
    public Permissions permission() {
        return Permissions.USER;
    }

    @Override
    public boolean playerOnly() {
        return false;
    }

    @Override
    public void run(CommandSender sender, String[] args) {
        GuardCommand gc = guardCommand != null ? guardCommand : (plugin != null ? plugin.guardCommand() : null);
        if (args.length > 0) {
            topic(sender, args[0].toLowerCase());
            return;
        }
        java.util.List<dev.zellys.guard.text.HelpPage.Row> rows = new java.util.ArrayList<>();
        if (sender instanceof org.bukkit.entity.Player) {
            rows.add(row("menu"));
        }
        if (gc != null) {
            for (Map.Entry<String, Subcommand> entry : gc.subcommands().entrySet()) {
                // "user" is the same screen as "menu": one line in the help is enough.
                if (entry.getKey().equals(entry.getValue().name()) && !entry.getKey().equals("menu") && !entry.getKey().equals("user")) {
                    Subcommand sub = entry.getValue();
                    if (sub.permission() == null || sub.permission().has(sender, plugin)) {
                        rows.add(row(sub.name()));
                    }
                }
            }
        }
        dev.zellys.guard.text.HelpPage.send(sender, plugin.translator(), "help.title", "help.hint", rows);
    }

    private dev.zellys.guard.text.HelpPage.Row row(String name) {
        var t = plugin.translator();
        String usage = t.raw("help.usage." + name);
        boolean has = usage != null && usage.startsWith("/zg");
        String example = t.raw("help.example." + name);
        return new dev.zellys.guard.text.HelpPage.Row(has ? usage : "/zg " + name,
            t.raw("help.cmd." + (name.equals("blockprot") ? "reloaded_bridge" : name)),
            example != null && example.startsWith("/zg") ? t.raw("help.example_label").replace("%s", example) : null);
    }

    private void topic(CommandSender sender, String name) {
        var t = plugin.translator();
        GuardCommand gc = guardCommand != null ? guardCommand : plugin.guardCommand();
        Subcommand sub = gc == null ? null : gc.subcommands().get(name);
        boolean module = dev.zellys.guard.config.ConfigFiles.MODULES.contains(name);
        if (sub == null && module) {
            moduleLines(sender, name, true);
            return;
        }
        if (sub == null || (sub.permission() != null && !sub.permission().has(sender, plugin))) {
            Messages.send(sender, t, TranslationKey.HELP_UNKNOWN_TOPIC, name);
            return;
        }
        var rows = new java.util.ArrayList<dev.zellys.guard.text.HelpPage.Row>();
        rows.add(row(sub.name()));
        dev.zellys.guard.text.HelpPage.send(sender, t, "help.title", "help.usage_legend", rows);
        String example = t.raw("help.example." + sub.name());
        if (example != null && example.startsWith("/zg")) {
            sender.sendMessage(Component.text("  " + t.raw("help.example_label").replace("%s", example), Messages.color(Messages.Tone.INFO)));
        }
        if (module) {
            moduleLines(sender, name, false);
        }
        if (sub.name().equals("claim")) {
            for (int i = 1; i <= 5; i++) {
                sender.sendMessage(Component.text("  " + t.raw("help.claim_howto_" + i), Messages.color(i == 1 ? Messages.Tone.SUCCESS : Messages.Tone.INFO)));
            }
        }
    }


    private void moduleLines(CommandSender sender, String module, boolean whole) {
        var t = plugin.translator();
        var lines = dev.zellys.guard.dialog.ConfigEditorDialog.moduleHelp(t, module);
        if (whole) {
            sender.sendMessage(Messages.prefixed(Component.text(t.getModuleTitle(module), Messages.color(Messages.Tone.SUCCESS))));
        }
        for (String line : whole ? lines : lines.subList(1, 2)) {
            sender.sendMessage(Component.text("  " + line, Messages.color(Messages.Tone.INFO)));
        }
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            GuardCommand gc = guardCommand != null ? guardCommand : (plugin != null ? plugin.guardCommand() : null);
            if (gc != null) {
                String prefix = args[0].toLowerCase();
                return java.util.stream.Stream.concat(gc.subcommands().values().stream()
                        .filter(sub -> sub.permission() == null || sub.permission().has(sender, plugin))
                        .map(Subcommand::name),
                        dev.zellys.guard.config.ConfigFiles.MODULES.stream()
                            .filter(id -> !gc.subcommands().containsKey(id)))
                    .distinct()
                    .filter(name -> name.startsWith(prefix))
                    .sorted()
                    .toList();
            }
        }
        return List.of();
    }
}
