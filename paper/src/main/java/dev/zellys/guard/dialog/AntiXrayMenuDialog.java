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
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class AntiXrayMenuDialog {
    private AntiXrayMenuDialog() {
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
                GuardDialogStyles.stripColor(t.get(TranslationKey.ANTIXRAY_MENU_TITLE)),
                GuardDialogStyles.PASTEL_GOLD,
                TextDecoration.BOLD
        );

        dev.zellys.guard.antixray.AntiXrayModule module = plugin.modules() != null && plugin.modules().isEnabled("antixray")
                ? plugin.modules().get("antixray").filter(dev.zellys.guard.antixray.AntiXrayModule.class::isInstance)
                        .map(dev.zellys.guard.antixray.AntiXrayModule.class::cast).orElse(null)
                : null;
        List<DialogBodyEntry> body = new java.util.ArrayList<>();
        body.add(DialogChrome.breadcrumb(t, TranslationKey.HUB_ADMIN_TITLE, TranslationKey.HUB_ANTIXRAY));
        body.add(DialogBodyEntry.icon(org.bukkit.Material.DIAMOND_ORE, Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.ANTIXRAY_MENU_HEADER)), GuardDialogStyles.SOFT_GRAY)));
        if (module == null) {
            body.add(DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.ANTIXRAY_UNAVAILABLE)), GuardDialogStyles.PASTEL_CORAL)));
        } else {
            for (String line : dev.zellys.guard.antixray.AntiXrayCommand.reportLines(plugin, module)) {
                body.add(DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(line), GuardDialogStyles.SOFT_BLUE)));
            }
        }
        List<DialogButton> actions = new java.util.ArrayList<>();
        if (module != null) {
            actions.add(new DialogButton("reports",
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.ANTIXRAY_MENU_REPORTS)), GuardDialogStyles.GOLD_ACCENT),
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.ANTIXRAY_MENU_REPORTS_TIP)), GuardDialogStyles.DARK_GRAY),
                    p -> show(plugin, p, backOrigin)));
            module.model().report(System.currentTimeMillis(), module.windowMillis()).stream().limit(10).forEach(stats -> {
                String name = stats.name();
                actions.add(new DialogButton("check:" + name,
                        Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.ANTIXRAY_MENU_CHECK, name)), GuardDialogStyles.SOFT_BLUE),
                        Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.ANTIXRAY_MENU_CHECK_TIP)), GuardDialogStyles.DARK_GRAY),
                        p -> {
                            p.performCommand("zg antixray check " + name);
                            show(plugin, p, backOrigin);
                        }));
                actions.add(new DialogButton("reset:" + name,
                        Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.ANTIXRAY_MENU_RESET, name)), GuardDialogStyles.PASTEL_CORAL),
                        Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.ANTIXRAY_MENU_RESET_TIP)), GuardDialogStyles.DARK_GRAY),
                        p -> DialogNavigation.confirm(plugin, p, title, t.get(TranslationKey.ANTIXRAY_MENU_RESET_CONFIRM, name), q -> {
                            q.performCommand("zg antixray reset " + name);
                            show(plugin, q, backOrigin);
                        }, q -> show(plugin, q, backOrigin))));
            });
        }
        if (module != null) {
            actions.add(DialogChrome.settingsButton(plugin, "antixray", DialogOrigin.ANTIXRAY, () -> show(plugin, player, backOrigin)));
        }
        DialogButton exit = DialogNavigation.backButton(plugin, backOrigin, null);

        bridge.showMultiAction(player, title, body, DialogChrome.grouped(actions, t,
                DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_OVERVIEW, "reports"),
                DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_USE, "check:*")), exit, 2);
    }
}
