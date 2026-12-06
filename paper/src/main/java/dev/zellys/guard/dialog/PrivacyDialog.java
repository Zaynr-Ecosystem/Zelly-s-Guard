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

import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Admin hub > Privacy and player data: connections, view, export, purge and (last, in danger colour) delete. */
public final class PrivacyDialog {
    private PrivacyDialog() {}

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin backOrigin) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            DialogUnavailable.notify(plugin, player);
            return;
        }
        Translator t = plugin.translator();
        if (!Permissions.ADMIN_OWNER.has(player, plugin)) {
            dev.zellys.guard.text.Messages.send(player, t, TranslationKey.CMD_NO_PERMISSION);
            return;
        }
        Component title = Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.PRIVACY_TITLE)), GuardDialogStyles.PASTEL_GOLD, TextDecoration.BOLD);
        List<DialogBodyEntry> body = List.of(DialogBodyEntry.text(
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.PRIVACY_BODY)), GuardDialogStyles.SOFT_GRAY)));
        List<DialogButton> actions = new ArrayList<>();
        actions.add(button(t, "data_network", TranslationKey.PRIVACY_NETWORK, TranslationKey.PRIVACY_NETWORK_TIP, GuardDialogStyles.GOLD_ACCENT,
                p -> NetworkDialog.show(plugin, p, backOrigin)));
        actions.add(button(t, "data_view", TranslationKey.PRIVACY_VIEW, TranslationKey.PRIVACY_VIEW_TIP, GuardDialogStyles.GOLD_ACCENT,
                p -> ask(plugin, p, backOrigin, name -> p.performCommand("zg data view " + name))));
        actions.add(button(t, "data_export", TranslationKey.PRIVACY_EXPORT, TranslationKey.PRIVACY_EXPORT_TIP, GuardDialogStyles.GOLD_ACCENT,
                p -> ask(plugin, p, backOrigin, name -> p.performCommand("zg data export " + name))));
        actions.add(button(t, "data_purge", TranslationKey.PRIVACY_PURGE, TranslationKey.PRIVACY_PURGE_TIP, GuardDialogStyles.GOLD_ACCENT, p -> {
            p.performCommand("zg data purge");
            show(plugin, p, backOrigin);
        }));
        actions.add(button(t, "data_delete", TranslationKey.HUB_DATA, TranslationKey.HUB_DATA_TIP, GuardDialogStyles.PASTEL_CORAL,
                p -> askDelete(plugin, p, backOrigin)));
        DialogButton exit = DialogNavigation.backButton(plugin, backOrigin, p -> AdminMenuDialog.show(plugin, p, backOrigin));
        bridge.showMultiAction(player, title, body, actions, exit, 1);
    }

    private static DialogButton button(Translator t, String id, TranslationKey label, TranslationKey tip, net.kyori.adventure.text.format.TextColor color,
                                       DialogButton.DialogClickHandler action) {
        return new DialogButton(id, Component.text(GuardDialogStyles.stripColor(t.get(label)), color),
                Component.text(GuardDialogStyles.stripColor(t.get(tip)), GuardDialogStyles.DARK_GRAY), action);
    }

    private static void ask(ZellysGuard plugin, Player player, DialogOrigin origin, java.util.function.Consumer<String> then) {
        Translator t = plugin.translator();
        ConfigValueDialog.openText(plugin, player, "player_data", t.get(TranslationKey.DATA_DELETE_PROMPT), "",
                value -> value.matches("\\S+") ? null : t.get(TranslationKey.DATA_INVALID_NAME),
                then, () -> show(plugin, player, origin));
    }

    private static void askDelete(ZellysGuard plugin, Player player, DialogOrigin origin) {
        Translator t = plugin.translator();
        ask(plugin, player, origin, name -> DialogNavigation.confirm(plugin, player,
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_CONFIRM_TITLE)), GuardDialogStyles.PASTEL_GOLD, TextDecoration.BOLD),
                t.get(TranslationKey.DATA_DELETE_CONFIRM, name), p -> {
                    p.performCommand("zg data delete " + name + " -y");
                    show(plugin, p, origin);
                }, p -> show(plugin, p, origin)));
    }
}
