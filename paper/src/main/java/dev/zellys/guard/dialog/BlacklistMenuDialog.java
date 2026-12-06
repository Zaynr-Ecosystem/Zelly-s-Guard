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

public final class BlacklistMenuDialog {
    private BlacklistMenuDialog() {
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
                GuardDialogStyles.stripColor(t.get(TranslationKey.BLACKLIST_MENU_TITLE)),
                GuardDialogStyles.PASTEL_GOLD,
                TextDecoration.BOLD
        );

        dev.zellys.guard.blacklist.BlacklistModule module = plugin.modules() != null && plugin.modules().isEnabled("blacklist")
                ? plugin.modules().get("blacklist").filter(dev.zellys.guard.blacklist.BlacklistModule.class::isInstance)
                        .map(dev.zellys.guard.blacklist.BlacklistModule.class::cast).orElse(null)
                : null;
        List<DialogBodyEntry> body = new java.util.ArrayList<>();
        body.add(DialogChrome.breadcrumb(t, TranslationKey.HUB_ADMIN_TITLE, TranslationKey.HUB_BLACKLIST));
        body.add(DialogBodyEntry.icon(org.bukkit.Material.BARRIER, Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.BLACKLIST_MENU_HEADER)), GuardDialogStyles.SOFT_GRAY)));
        List<DialogButton> actions = new java.util.ArrayList<>();
        if (module == null) {
            body.add(DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.BLACKLIST_UNAVAILABLE)), GuardDialogStyles.PASTEL_CORAL)));
        } else {
            List<String> denied = module.schema().deniedBlocks;
            body.add(DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.BLACKLIST_LIST,
                    denied.isEmpty() ? t.get(TranslationKey.CMD_NONE) : String.join(", ", denied))), GuardDialogStyles.SOFT_BLUE)));
            actions.add(new DialogButton("add_hand",
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.BLACKLIST_MENU_ADD_HAND)), GuardDialogStyles.GOLD_ACCENT),
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.BLACKLIST_MENU_ADD_HAND_TIP)), GuardDialogStyles.DARK_GRAY),
                    p -> {
                        org.bukkit.Material held = p.getInventory().getItemInMainHand().getType();
                        if (!held.isAir()) {
                            p.performCommand("zg blacklist add " + held.name());
                        }
                        show(plugin, p, backOrigin);
                    }));
            actions.add(new DialogButton("add_name",
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.BLACKLIST_MENU_ADD_NAME)), GuardDialogStyles.GOLD_ACCENT),
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.BLACKLIST_MENU_ADD_NAME_TIP)), GuardDialogStyles.DARK_GRAY),
                    p -> showAddByName(plugin, p, backOrigin)));
            for (String entry : denied.stream().limit(20).toList()) {
                actions.add(new DialogButton("remove_" + entry.toLowerCase(java.util.Locale.ROOT),
                        Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.BLACKLIST_MENU_REMOVE, entry)), GuardDialogStyles.PASTEL_CORAL),
                        Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.BLACKLIST_MENU_REMOVE_TIP)), GuardDialogStyles.DARK_GRAY),
                        p -> DialogNavigation.confirm(plugin, p, title, t.get(TranslationKey.BLACKLIST_MENU_REMOVE_CONFIRM, entry), q -> {
                            q.performCommand("zg blacklist remove " + entry);
                            show(plugin, q, backOrigin);
                        }, q -> show(plugin, q, backOrigin))));
            }
        }
        if (module != null) {
            actions.add(DialogChrome.settingsButton(plugin, "blacklist", DialogOrigin.BLACKLIST, () -> show(plugin, player, backOrigin)));
        }
        DialogButton exit = DialogNavigation.backButton(plugin, backOrigin, null);

        bridge.showMultiAction(player, title, body, DialogChrome.grouped(actions, t,
                DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_USE, "add_hand", "add_name")), exit, 2);
    }

    static void showAddByName(ZellysGuard plugin, Player player, DialogOrigin backOrigin) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            return;
        }
        Translator t = plugin.translator();
        Component title = Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.BLACKLIST_MENU_TITLE)),
                GuardDialogStyles.PASTEL_GOLD, TextDecoration.BOLD);
        List<DialogBodyEntry> body = List.of(
                DialogChrome.breadcrumb(t, TranslationKey.HUB_ADMIN_TITLE, TranslationKey.HUB_BLACKLIST, TranslationKey.BLACKLIST_MENU_ADD_NAME),
                DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.BLACKLIST_MENU_ADD_NAME_TIP)), GuardDialogStyles.SOFT_GRAY)));
        DialogTextField field = DialogTextField.of("blacklist_material",
                Component.text(t.get(TranslationKey.BLACKLIST_MENU_ADD_NAME_FIELD)), "", t.get(TranslationKey.BLACKLIST_MENU_ADD_NAME));
        DialogButton back = DialogNavigation.backButton(plugin, DialogOrigin.BLACKLIST, p -> show(plugin, p, backOrigin));
        bridge.showValueInput(player, title, body, field, raw -> {
            String name = raw == null ? "" : raw.trim();
            if (name.matches("[A-Za-z0-9_:]{1,64}")) {
                player.performCommand("zg blacklist add " + name);
            } else {
                Messages.send(player, t, TranslationKey.BLACKLIST_INVALID, name);
            }
            show(plugin, player, backOrigin);
        }, back);
    }
}
