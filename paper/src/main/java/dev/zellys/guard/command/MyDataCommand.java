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
import dev.zellys.guard.privacy.PlayerDataExport;
import dev.zellys.guard.text.Messages;
import dev.zellys.guard.thread.ThreadRouter;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** {@code /zg mydata [view|export]}: a player sees and exports what Guard stored about them. */
public final class MyDataCommand implements Subcommand {
    private final ZellysGuard plugin;

    public MyDataCommand(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    @Override
    public String name() {
        return "mydata";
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
        String action = args.length == 0 ? "view" : args[0].toLowerCase(Locale.ROOT);
        if (args.length > 1 || !action.equals("view") && !action.equals("export")) {
            Messages.send(player, plugin.translator(), TranslationKey.MYDATA_USAGE);
            return;
        }
        if (args.length == 0 && plugin.guardConfig().useDialogs()) {
            dev.zellys.guard.dialog.MyDataDialog.show(plugin, player, dev.zellys.guard.dialog.DialogOrigin.NONE);
            return;
        }
        if (action.equals("export")) {
            export(plugin, player);
        } else {
            view(plugin, player);
        }
    }

    public static void view(ZellysGuard plugin, Player player) {
        PlayerDataExport.collect(plugin, player.getUniqueId(), player.getName()).whenComplete((data, failed) -> {
            if (failed != null) {
                fail(plugin, player, failed);
            } else {
                ThreadRouter.owner(plugin, player, () -> show(plugin, player, data));
            }
        });
    }

    public static void export(ZellysGuard plugin, Player player) {
        if (!plugin.guardConfig().flagAt("privacy.export_enabled", true)) {
            Messages.send(player, plugin.translator(), TranslationKey.DATA_EXPORT_DISABLED);
            return;
        }
        PlayerDataExport.collect(plugin, player.getUniqueId(), player.getName()).whenComplete((data, failed) -> {
            if (failed != null) {
                fail(plugin, player, failed);
                return;
            }
            try {
                Path file = PlayerDataExport.write(plugin.getDataFolder().toPath(), data);
                ThreadRouter.owner(plugin, player, () -> Messages.send(player, plugin.translator(), TranslationKey.MYDATA_EXPORTED,
                        plugin.getDataFolder().toPath().relativize(file)));
            } catch (IOException writeFailed) {
                fail(plugin, player, writeFailed);
            }
        });
    }

    private static void fail(ZellysGuard plugin, Player player, Throwable cause) {
        plugin.getLogger().log(Level.WARNING, plugin.translator().get(TranslationKey.DATA_FAILED), cause);
        ThreadRouter.owner(plugin, player, () -> Messages.send(player, plugin.translator(), TranslationKey.DATA_EXPORT_FAILED));
    }

    /** The chat summary, shared with {@code /zg data view <player>}. */
    public static void show(ZellysGuard plugin, CommandSender to, PlayerDataExport.Snapshot data) {
        for (String line : lines(plugin, data)) {
            to.sendMessage(Messages.raw(line, Messages.Tone.INFO));
        }
    }

    public static List<String> lines(ZellysGuard plugin, PlayerDataExport.Snapshot data) {
        var t = plugin.translator();
        String who = data.name() == null ? data.id().toString() : data.name();
        if (data.empty()) {
            return List.of(t.get(TranslationKey.DATA_VIEW_NONE, who));
        }
        List<String> lines = new java.util.ArrayList<>();
        lines.add(t.get(TranslationKey.DATA_VIEW_HEADER, who));
        if (data.claimName() != null) {
            lines.add(t.get(TranslationKey.DATA_VIEW_NAME, data.claimName()));
        }
        if (data.claimBlocksEarned() != null) {
            lines.add(t.get(TranslationKey.DATA_VIEW_BLOCKS, Math.round(data.claimBlocksEarned()), data.claimBlocksBonus()));
        }
        lines.add(t.get(TranslationKey.DATA_VIEW_REGIONS, data.regions().size()));
        lines.add(t.get(TranslationKey.DATA_VIEW_LOGS, data.loggedActions(),
                data.firstAction() == 0 ? "-" : Instant.ofEpochMilli(data.firstAction()).toString().substring(0, 10),
                data.lastAction() == 0 ? "-" : Instant.ofEpochMilli(data.lastAction()).toString().substring(0, 10)));
        lines.add(t.get(TranslationKey.DATA_VIEW_GRAVES, data.graves()));
        return lines;
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        if (args.length > 1) {
            return List.of();
        }
        String typed = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        return List.of("view", "export").stream().filter(option -> option.startsWith(typed)).toList();
    }
}
