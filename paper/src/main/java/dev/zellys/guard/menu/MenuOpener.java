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
package dev.zellys.guard.menu;

import dev.zellys.guard.text.Messages;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.dialog.AdminMenuDialog;
import dev.zellys.guard.dialog.AntiXrayMenuDialog;
import dev.zellys.guard.dialog.BlacklistMenuDialog;
import dev.zellys.guard.dialog.CombatMenuDialog;
import dev.zellys.guard.dialog.DialogOrigin;
import dev.zellys.guard.dialog.GravesMenuDialog;
import dev.zellys.guard.dialog.IntegrationsMenuDialog;
import dev.zellys.guard.dialog.LoggingMenuDialog;
import dev.zellys.guard.dialog.StonesMenuDialog;
import dev.zellys.guard.dialog.UserMenuDialog;
import dev.zellys.guard.link.NexusLink;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class MenuOpener {
    private MenuOpener() {
    }

    public static void openUserMenu(@NotNull ZellysGuard plugin, @NotNull Player player) {
        openUserMenu(plugin, player, DialogOrigin.NONE);
    }

    public static void openUserMenu(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin origin) {
        if (NexusLink.shouldSkipAuth(player)) {
            NexusLink.notifyAuthRequired(plugin, player);
            return;
        }
        UserMenuDialog.show(plugin, player, origin);
    }

    public static void openAdminMenu(@NotNull ZellysGuard plugin, @NotNull Player player) {
        openAdminMenu(plugin, player, DialogOrigin.NONE);
    }

    public static void openAdminMenu(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin origin) {
        if (NexusLink.shouldSkipAuth(player)) {
            NexusLink.notifyAuthRequired(plugin, player);
            return;
        }
        if (!Permissions.ADMIN.has(player, plugin)) {
            Messages.send(player, plugin.translator(), TranslationKey.CMD_NO_PERMISSION);
            return;
        }

        AdminMenuDialog.show(plugin, player, origin);
    }

    public static void openStonesMenu(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin origin) {
        if (NexusLink.shouldSkipAuth(player)) {
            NexusLink.notifyAuthRequired(plugin, player);
            return;
        }
        StonesMenuDialog.show(plugin, player, origin);
    }

    public static void openGravesMenu(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin origin) {
        if (NexusLink.shouldSkipAuth(player)) {
            NexusLink.notifyAuthRequired(plugin, player);
            return;
        }
        GravesMenuDialog.show(plugin, player, origin);
    }

    public static void openCombatMenu(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin origin) {
        if (NexusLink.shouldSkipAuth(player)) {
            NexusLink.notifyAuthRequired(plugin, player);
            return;
        }
        CombatMenuDialog.show(plugin, player, origin);
    }

    public static void openLoggingMenu(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin origin) {
        if (NexusLink.shouldSkipAuth(player)) {
            NexusLink.notifyAuthRequired(plugin, player);
            return;
        }
        LoggingMenuDialog.show(plugin, player, origin);
    }

    public static void openAntiXrayMenu(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin origin) {
        if (NexusLink.shouldSkipAuth(player)) {
            NexusLink.notifyAuthRequired(plugin, player);
            return;
        }
        AntiXrayMenuDialog.show(plugin, player, origin);
    }

    public static void openBlacklistMenu(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin origin) {
        if (NexusLink.shouldSkipAuth(player)) {
            NexusLink.notifyAuthRequired(plugin, player);
            return;
        }
        BlacklistMenuDialog.show(plugin, player, origin);
    }

    public static void openIntegrationsMenu(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin origin) {
        if (NexusLink.shouldSkipAuth(player)) {
            NexusLink.notifyAuthRequired(plugin, player);
            return;
        }
        IntegrationsMenuDialog.show(plugin, player, origin);
    }
}
