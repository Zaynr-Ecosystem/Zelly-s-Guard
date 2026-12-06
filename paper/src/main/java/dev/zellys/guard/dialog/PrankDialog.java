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
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class PrankDialog {

    private PrankDialog() {}

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player) {
        show(plugin, player, DialogOrigin.NONE);
    }

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin backOrigin) {
        showForTarget(plugin, player, null, backOrigin);
    }

    public static void showForTarget(@NotNull ZellysGuard plugin, @NotNull Player player, @Nullable Player target, @NotNull DialogOrigin backOrigin) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            DialogUnavailable.notify(plugin, player);
            return;
        }

        Translator t = plugin.translator();
        Component title = Component.text(
            target != null
                ? GuardDialogStyles.stripColor(t.get(TranslationKey.PRANK_TITLE_TARGET, target.getName()))
                : GuardDialogStyles.stripColor(t.get(TranslationKey.PRANK_TITLE)),
            GuardDialogStyles.PASTEL_GOLD,
            TextDecoration.BOLD
        );

        List<DialogBodyEntry> body = List.of(
            DialogBodyEntry.text(Component.text(
                target != null
                    ? GuardDialogStyles.stripColor(t.get(TranslationKey.PRANK_SELECT_TARGET, target.getName()))
                    : GuardDialogStyles.stripColor(t.get(TranslationKey.PRANK_SELECT)),
                GuardDialogStyles.SOFT_GRAY
            ))
        );

        List<DialogButton> actions = new ArrayList<>();
        String[] levels = {"1", "2", "3", "4", "5", "5.5", "6"};
        for (String lvl : levels) {
            String btnId = "level_" + lvl.replace('.', '_');
            actions.add(new DialogButton(
                btnId,
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.PRANK_BTN_LEVEL, lvl)), "6".equals(lvl) ? GuardDialogStyles.PASTEL_CORAL : GuardDialogStyles.GOLD_ACCENT),
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.PRANK_BTN_LEVEL_TIP, lvl)), GuardDialogStyles.DARK_GRAY),
                p -> triggerPrank(plugin, p, target, lvl, backOrigin)
            ));
        }


        DialogButton exit = DialogNavigation.backButton(plugin, backOrigin, null);

        bridge.showMultiAction(player, title, body, actions, exit, 2);
    }

    private static void triggerPrank(ZellysGuard plugin, Player sender, @Nullable Player target, String level, DialogOrigin backOrigin) {
        if (target != null) {
            sender.performCommand("zg prank " + target.getName() + " " + level);
        } else {
            sender.performCommand("zg prank " + sender.getName() + " " + level);
        }
        showForTarget(plugin, sender, target, backOrigin);
    }
}
