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
package dev.zellys.guard.dialog;

import dev.zellys.guard.text.Messages;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.link.BlockProtLink;
import dev.zellys.guard.link.NexusLink;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.jetbrains.annotations.NotNull;

public final class IntegrationsMenuDialog {
    private IntegrationsMenuDialog() {
    }

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player) {
        show(plugin, player, DialogOrigin.NONE);
    }

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin backOrigin) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            DialogUnavailable.notify(plugin, player);
            return;
        }

        Translator t = plugin.translator();
        if (!Permissions.ADMIN_T1.has(player, plugin)) {
            Messages.send(player, t, TranslationKey.CMD_NO_PERMISSION);
            return;
        }

        Component title = Component.text(
                GuardDialogStyles.stripColor(t.get(TranslationKey.INTEGRATIONS_MENU_TITLE)),
                GuardDialogStyles.PASTEL_GOLD,
                TextDecoration.BOLD
        );

        PluginManager pm = plugin.getServer().getPluginManager();
        boolean nexus = NexusLink.present();
        BlockProtLink bp = BlockProtLink.of(plugin);
        boolean bpInstalled = bp.isInstalled();
        boolean floodgate = pm.getPlugin("floodgate") != null;
        boolean lp = pm.getPlugin("LuckPerms") != null;
        boolean papi = pm.getPlugin("PlaceholderAPI") != null;

        String connectedList = (nexus ? GuardDialogStyles.stripColor(t.get(TranslationKey.INTEGRATIONS_MENU_NEXUS)) + " " : "")
                + (bpInstalled ? GuardDialogStyles.stripColor(t.get(TranslationKey.INTEGRATIONS_MENU_BLOCKPROT_RELOADED)) : "");
        if (connectedList.isBlank()) {
            connectedList = GuardDialogStyles.stripColor(t.get(TranslationKey.CMD_NONE));
        }

        List<DialogBodyEntry> body = List.of(
                DialogChrome.breadcrumb(t, TranslationKey.HUB_ADMIN_TITLE, TranslationKey.HUB_INTEGRATIONS),
                DialogBodyEntry.icon(org.bukkit.Material.REPEATER, Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.INTEGRATIONS_MENU_HEADER)), GuardDialogStyles.SOFT_GRAY)),
                DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.INTEGRATIONS_MENU_CONNECTED, connectedList.trim())), GuardDialogStyles.GOLD_ACCENT))
        );

        String foundWord = GuardDialogStyles.stripColor(t.get(TranslationKey.STATUS_FOUND));
        String notFoundWord = GuardDialogStyles.stripColor(t.get(TranslationKey.STATUS_NOT_FOUND));

        List<DialogButton> actions = new ArrayList<>();
        actions.add(new DialogButton(
                "nexus",
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.INTEGRATIONS_MENU_NEXUS)),
                        nexus ? GuardDialogStyles.PASTEL_MINT : GuardDialogStyles.PASTEL_CORAL),
                Component.text(GuardDialogStyles.stripColor(t.get(nexus ? TranslationKey.INTEGRATIONS_MENU_NEXUS_TIP : TranslationKey.LINK_NEXUS_ABSENT)), GuardDialogStyles.DARK_GRAY),
                p -> {
                    if (nexus) {
                        bridge.closeDialog(p);
                        p.performCommand("zn");
                    } else {
                        Messages.send(p, t, TranslationKey.LINK_NEXUS_ABSENT);
                        show(plugin, p, backOrigin);
                    }
                }
        ));

        actions.add(new DialogButton(
                "blockprot_reloaded",
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.INTEGRATIONS_MENU_BLOCKPROT_RELOADED)),
                        bpInstalled ? GuardDialogStyles.PASTEL_MINT : GuardDialogStyles.PASTEL_CORAL),
                Component.text(GuardDialogStyles.stripColor(t.get(bpInstalled ? TranslationKey.INTEGRATIONS_MENU_BLOCKPROT_TIP : TranslationKey.LOCK_BLOCKPROT_MISSING)), GuardDialogStyles.DARK_GRAY),
                p -> {
                    if (bpInstalled) {
                        bridge.closeDialog(p);
                        bp.openAdminMenu(p);
                    } else {
                        Messages.send(p, t, TranslationKey.LOCK_BLOCKPROT_MISSING);
                        show(plugin, p, backOrigin);
                    }
                }
        ));

        actions.add(new DialogButton(
                "floodgate",
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.INTEGRATIONS_MENU_FLOODGATE)),
                        floodgate ? GuardDialogStyles.PASTEL_MINT : GuardDialogStyles.PASTEL_CORAL),
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.INTEGRATIONS_MENU_FLOODGATE_TIP)), GuardDialogStyles.DARK_GRAY),
                p -> {
                    Messages.send(p, t, TranslationKey.INTEGRATIONS_STATUS_LINE, t.get(TranslationKey.INTEGRATIONS_MENU_FLOODGATE), floodgate ? foundWord : notFoundWord);
                    show(plugin, p, backOrigin);
                }
        ));

        actions.add(new DialogButton(
                "luckperms",
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.INTEGRATIONS_MENU_PERMS)),
                        lp ? GuardDialogStyles.PASTEL_MINT : GuardDialogStyles.PASTEL_CORAL),
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.INTEGRATIONS_MENU_PERMS_TIP)), GuardDialogStyles.DARK_GRAY),
                p -> {
                    Messages.send(p, t, TranslationKey.INTEGRATIONS_STATUS_LINE, t.get(TranslationKey.INTEGRATIONS_MENU_PERMS), lp ? foundWord : notFoundWord);
                    show(plugin, p, backOrigin);
                }
        ));

        actions.add(new DialogButton(
                "papi",
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.INTEGRATIONS_MENU_PAPI)),
                        papi ? GuardDialogStyles.PASTEL_MINT : GuardDialogStyles.PASTEL_CORAL),
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.INTEGRATIONS_MENU_PAPI_TIP)), GuardDialogStyles.DARK_GRAY),
                p -> {
                    Messages.send(p, t, TranslationKey.INTEGRATIONS_STATUS_LINE, t.get(TranslationKey.INTEGRATIONS_MENU_PAPI), papi ? foundWord : notFoundWord);
                    show(plugin, p, backOrigin);
                }
        ));

        actions.add(DialogChrome.settingsButton(plugin, "integrations", DialogOrigin.INTEGRATIONS, () -> show(plugin, player, backOrigin)));

        DialogButton exit = DialogNavigation.backButton(plugin, backOrigin, null);

        bridge.showMultiAction(player, title, body, DialogChrome.grouped(actions, t,
                DialogChrome.Group.of(TranslationKey.HUB_CONNECTED_SECTION, "nexus", "blockprot_reloaded", "floodgate", "luckperms", "papi")), exit, 2);
    }
}
