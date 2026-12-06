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
import dev.zellys.guard.dialog.AboutDialog;
import dev.zellys.guard.dialog.DialogBridgeFactory;
import dev.zellys.guard.dialog.DialogOrigin;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class AboutCommand implements Subcommand {
    private final ZellysGuard plugin;

    public AboutCommand(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    @Override
    public String name() {
        return "about";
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
        if (sender instanceof Player player && plugin.guardConfig() != null && plugin.guardConfig().dialogs()
                && DialogBridgeFactory.isPaperDialogAvailable()) {
            AboutDialog.show(plugin, player, DialogOrigin.NONE);
        } else {
            Messages.send(sender, plugin.translator(), TranslationKey.HUB_VERSION, plugin.getPluginMeta().getVersion());
            Messages.send(sender, plugin.translator(), TranslationKey.BOOT_TAGLINE);
            Messages.send(sender, plugin.translator(), TranslationKey.BOOT_PLATFORM);
            Messages.send(sender, plugin.translator(), TranslationKey.BOOT_MOJANG_NOTICE);
            Messages.send(sender, plugin.translator(), DialogBridgeFactory.isPaperDialogAvailable()
                    ? TranslationKey.HUB_DIALOGS_AVAILABLE : TranslationKey.HUB_DIALOGS_MISSING);
        }
    }
}
