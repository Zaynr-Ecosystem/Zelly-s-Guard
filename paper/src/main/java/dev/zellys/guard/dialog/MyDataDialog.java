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

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.command.MyDataCommand;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.menu.MenuOpener;
import dev.zellys.guard.privacy.PlayerDataExport;
import dev.zellys.guard.thread.ThreadRouter;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** User menu > My data: what Guard stored about the player, with an Export button. */
public final class MyDataDialog {
    private MyDataDialog() {}

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin backOrigin) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            DialogUnavailable.notify(plugin, player);
            return;
        }
        PlayerDataExport.collect(plugin, player.getUniqueId(), player.getName()).whenComplete((data, failed) ->
                ThreadRouter.owner(plugin, player, () -> render(plugin, player, bridge, backOrigin, data)));
    }

    private static void render(ZellysGuard plugin, Player player, DialogBridge bridge, DialogOrigin backOrigin, PlayerDataExport.Snapshot data) {
        Translator t = plugin.translator();
        Component title = Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.MYDATA_TITLE)), GuardDialogStyles.PASTEL_GOLD, TextDecoration.BOLD);
        List<DialogBodyEntry> body = new ArrayList<>();
        if (data == null) {
            body.add(DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DATA_EXPORT_FAILED)), GuardDialogStyles.SOFT_GRAY)));
        } else {
            for (String line : MyDataCommand.lines(plugin, data)) {
                body.add(DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(line), GuardDialogStyles.SOFT_GRAY)));
            }
        }
        body.add(DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.MYDATA_FOOTER)), GuardDialogStyles.DARK_GRAY)));
        List<DialogButton> actions = new ArrayList<>();
        if (plugin.guardConfig().flagAt("privacy.export_enabled", true)) {
            actions.add(new DialogButton("data_export", Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.MYDATA_EXPORT)), GuardDialogStyles.GOLD_ACCENT),
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.MYDATA_EXPORT_TIP)), GuardDialogStyles.DARK_GRAY), p -> {
                        MyDataCommand.export(plugin, p);
                        show(plugin, p, backOrigin);
                    }));
        }
        DialogButton exit = DialogNavigation.backButton(plugin, backOrigin, p -> MenuOpener.openUserMenu(plugin, p));
        bridge.showMultiAction(player, title, body, actions, exit, 1);
    }
}
