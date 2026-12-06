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
import dev.zellys.guard.logging.LoggingModule;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class LoggingMenuDialog {
    private LoggingMenuDialog() {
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
                GuardDialogStyles.stripColor(t.get(TranslationKey.LOG_MENU_TITLE)),
                GuardDialogStyles.PASTEL_GOLD,
                TextDecoration.BOLD
        );

        LoggingModule loggingModule = plugin.loggingModule();
        boolean enabled = loggingModule != null && loggingModule.isEnabled();

        List<DialogBodyEntry> body;
        List<DialogButton> actions;

        if (!enabled) {
            body = List.of(
                    DialogChrome.breadcrumb(t, TranslationKey.HUB_ADMIN_TITLE, TranslationKey.HUB_LOGGING),
                    DialogBodyEntry.icon(org.bukkit.Material.WRITABLE_BOOK, Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.LOG_MENU_HEADER)), GuardDialogStyles.SOFT_GRAY)),
                    DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.LOG_UNAVAILABLE)), GuardDialogStyles.PASTEL_CORAL))
            );
            actions = new java.util.ArrayList<>();
        } else {
            boolean inspecting = loggingModule.isInspecting(player.getUniqueId());
            body = List.of(
                    DialogChrome.breadcrumb(t, TranslationKey.HUB_ADMIN_TITLE, TranslationKey.HUB_LOGGING),
                    DialogBodyEntry.icon(org.bukkit.Material.WRITABLE_BOOK, Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.LOG_MENU_HEADER)), GuardDialogStyles.SOFT_GRAY)),
                    DialogBodyEntry.text(Component.text(
                            GuardDialogStyles.stripColor(t.get(inspecting ? TranslationKey.LOG_INSPECT_ON : TranslationKey.LOG_INSPECT_OFF)),
                            inspecting ? GuardDialogStyles.PASTEL_MINT : GuardDialogStyles.SOFT_BLUE))
            );
            actions = new java.util.ArrayList<>(List.of(
                    new DialogButton(
                            "inspect",
                            GuardDialogStyles.toggleButtonLabel(GuardDialogStyles.stripColor(t.get(TranslationKey.LOG_MENU_INSPECT)), inspecting),
                            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.LOG_MENU_INSPECT_TIP))),
                            p -> p.performCommand("zg log inspect")
                    ),
                    new DialogButton(
                            "lookup",
                            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.LOG_MENU_LOOKUP)), GuardDialogStyles.SOFT_BLUE),
                            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.LOG_MENU_LOOKUP_TIP))),
                            p -> p.performCommand("zg log lookup")
                    ),
                    new DialogButton(
                            "preview",
                            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.LOG_MENU_PREVIEW)), GuardDialogStyles.SOFT_BLUE),
                            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.LOG_MENU_PREVIEW_TIP))),
                            p -> showPreviewInput(plugin, p, backOrigin, false)
                    ),
                    new DialogButton(
                            "restore",
                            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.LOG_MENU_RESTORE)), GuardDialogStyles.SOFT_BLUE),
                            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.LOG_MENU_RESTORE_TIP))),
                            p -> showPreviewInput(plugin, p, backOrigin, true)
                    )
            ));
            if (loggingModule.pendingPreview(player.getUniqueId()) != null) {
                actions.add(new DialogButton(
                        "apply",
                        Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.LOG_MENU_APPLY)), GuardDialogStyles.PASTEL_MINT),
                        Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.LOG_MENU_APPLY_TIP))),
                        p -> {
                            p.performCommand("zg log apply");
                            show(plugin, p, backOrigin);
                        }
                ));
                actions.add(new DialogButton(
                        "cancel",
                        Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.LOG_MENU_CANCEL)), GuardDialogStyles.PASTEL_CORAL),
                        Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.LOG_MENU_CANCEL_TIP))),
                        p -> {
                            p.performCommand("zg log cancel");
                            show(plugin, p, backOrigin);
                        }
                ));
            }
            if (Permissions.ADMIN_T3.has(player, plugin)) {
                actions.add(new DialogButton(
                        "purge",
                        Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.LOG_MENU_PURGE)), GuardDialogStyles.PASTEL_CORAL),
                        Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.LOG_MENU_PURGE_TIP))),
                        p -> showPurgeInput(plugin, p, backOrigin)
                ));
            }
            actions.add(DialogChrome.settingsButton(plugin, "logging", DialogOrigin.LOGGING, () -> show(plugin, player, backOrigin)));
        }

        DialogButton exit = DialogNavigation.backButton(plugin, backOrigin, null);

        bridge.showMultiAction(player, title, body, DialogChrome.grouped(actions, t,
                DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_USE, "inspect", "lookup"),
                DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_MAINTENANCE, "preview", "restore", "apply", "cancel")), exit, 2);
    }

    static void showPurgeInput(ZellysGuard plugin, Player player, DialogOrigin backOrigin) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null || !Permissions.ADMIN_T3.has(player, plugin)) {
            return;
        }
        Translator t = plugin.translator();
        Component title = Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.LOG_MENU_PURGE)),
                GuardDialogStyles.PASTEL_GOLD, TextDecoration.BOLD);
        List<DialogBodyEntry> body = List.of(
                DialogChrome.breadcrumb(t, TranslationKey.HUB_ADMIN_TITLE, TranslationKey.HUB_LOGGING, TranslationKey.LOG_MENU_PURGE),
                DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.LOG_MENU_PURGE_TIP)), GuardDialogStyles.SOFT_GRAY)));
        DialogTextField field = DialogTextField.of("log_purge",
                Component.text(t.get(TranslationKey.LOG_MENU_PURGE_FIELD)), "t:30d", t.get(TranslationKey.LOG_MENU_PURGE));
        DialogButton back = DialogNavigation.backButton(plugin, DialogOrigin.LOGGING, p -> show(plugin, p, backOrigin));
        bridge.showValueInput(player, title, body, field, raw -> {
            String age = raw == null ? "" : raw.trim().toLowerCase(java.util.Locale.ROOT);
            if (!age.startsWith("t:")) {
                age = "t:" + age;
            }
            if (!age.matches("t:[0-9]+[smhd]")) {
                Messages.send(player, t, TranslationKey.CMD_USAGE, "/zg log purge t:<time>");
                show(plugin, player, backOrigin);
                return;
            }
            String filter = age;
            DialogNavigation.confirm(plugin, player, title, t.get(TranslationKey.LOG_MENU_PURGE_CONFIRM, filter.substring(2)), q -> {
                q.performCommand("zg log purge " + filter);
                show(plugin, q, backOrigin);
            }, q -> show(plugin, q, backOrigin));
        }, back);
    }

    static void showPreviewInput(ZellysGuard plugin, Player player, DialogOrigin backOrigin, boolean restore) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            return;
        }
        Translator t = plugin.translator();
        TranslationKey titleKey = restore ? TranslationKey.LOG_MENU_RESTORE : TranslationKey.LOG_MENU_PREVIEW;
        TranslationKey tipKey = restore ? TranslationKey.LOG_MENU_RESTORE_TIP : TranslationKey.LOG_MENU_PREVIEW_TIP;
        String sub = restore ? "restore" : "rollback";
        Component title = Component.text(GuardDialogStyles.stripColor(t.get(titleKey)),
                GuardDialogStyles.PASTEL_GOLD, TextDecoration.BOLD);
        List<DialogBodyEntry> body = List.of(DialogBodyEntry.text(Component.text(
                GuardDialogStyles.stripColor(t.get(tipKey)), GuardDialogStyles.SOFT_GRAY)));
        DialogTextField field = DialogTextField.of("log_filters",
                Component.text(t.get(TranslationKey.LOG_MENU_PREVIEW_FIELD)), "t:1h r:10", t.get(titleKey));
        DialogButton back = DialogNavigation.backButton(plugin, DialogOrigin.LOGGING, p -> show(plugin, p, backOrigin));
        bridge.showValueInput(player, title, body, field, raw -> {
            String filters = raw == null ? "" : raw.trim();
            if (!filters.matches("[A-Za-z0-9_:. ]{0,120}")) {
                Messages.send(player, t, TranslationKey.CMD_USAGE, "/zg log " + sub + " u:<player> t:<time> r:<radius> #preview");
                show(plugin, player, backOrigin);
                return;
            }
            player.performCommand(("zg log " + sub + " " + filters + " #preview").replaceAll(" +", " "));
            bridge.closeDialog(player);
        }, back);
    }
}
