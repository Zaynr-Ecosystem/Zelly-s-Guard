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
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.dialog.DialogBridgeFactory;
import dev.zellys.guard.dialog.DialogOrigin;
import dev.zellys.guard.dialog.ModulesDialog;
import dev.zellys.guard.setup.ModulesOverview;
import dev.zellys.guard.text.Messages;
import java.util.List;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** /zg modules: every module by group with its state and purpose; a screen for players, chat lines for the console. */
public final class ModulesCommand implements Subcommand {
    private final ZellysGuard plugin;

    public ModulesCommand(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    @Override
    public String name() {
        return "modules";
    }

    @Override
    public Permissions permission() {
        return Permissions.MODULES;
    }

    @Override
    public boolean playerOnly() {
        return false;
    }

    @Override
    public void run(CommandSender sender, String[] args) {
        if (sender instanceof Player player && plugin.guardConfig() != null && plugin.guardConfig().dialogs()
                && DialogBridgeFactory.isPaperDialogAvailable()) {
            ModulesDialog.show(plugin, player, DialogOrigin.NONE);
        } else {
            send(sender, plugin.translator(), id -> ModulesOverview.running(plugin, id), Permissions.ADMIN.has(sender, plugin));
        }
    }

    /** The chat form of the overview: a header, then each group with one line per module. */
    public static void send(CommandSender to, Translator t, java.util.function.Predicate<String> enabled, boolean admin) {
        List<ModulesOverview.Section> sections = ModulesOverview.sections(t, enabled);
        Messages.send(to, t, TranslationKey.MODULES_HEADER, ModulesOverview.on(sections), ModulesOverview.total(sections));
        for (ModulesOverview.Section section : sections) {
            Messages.send(to, t, TranslationKey.MODULES_GROUP, t.get(section.group().title()));
            for (ModulesOverview.Row row : section.rows()) {
                Messages.send(to, t, TranslationKey.MODULES_LINE, row.title(),
                        t.get(row.on() ? TranslationKey.STATUS_ON : TranslationKey.STATUS_OFF), row.description());
            }
        }
        Messages.send(to, t, admin ? TranslationKey.MODULES_FOOTER_ADMIN : TranslationKey.MODULES_FOOTER_PLAYER);
    }
}
