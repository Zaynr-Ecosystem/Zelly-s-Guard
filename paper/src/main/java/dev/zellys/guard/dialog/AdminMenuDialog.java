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
import dev.zellys.guard.menu.MenuOpener;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class AdminMenuDialog {
    private AdminMenuDialog() {}

    static final java.util.Set<String> TIER_ONE_ENTRIES = java.util.Set.of("integrations", "logging", "antixray", "blacklist");

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player) {
        show(plugin, player, DialogOrigin.NONE);
    }

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin backOrigin) {
        DialogNavigation.adminOpenedFrom(player, backOrigin);
        render(plugin, player, backOrigin);
    }

    /** Back from an admin sub-screen: the hub keeps showing Back or Close as it did when it was opened. */
    public static void showReturn(@NotNull ZellysGuard plugin, @NotNull Player player) {
        render(plugin, player, DialogNavigation.adminOrigin(player));
    }

    private static void render(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin backOrigin) {
        DialogNavigation.forget(player);
        if (!Permissions.ADMIN.has(player, plugin)) {
            Messages.send(player, plugin.translator(), TranslationKey.CMD_NO_PERMISSION);
            return;
        }
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            DialogUnavailable.notify(plugin, player);
            return;
        }

        Translator t = plugin.translator();
        Component title = Component.text(
            GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_ADMIN_TITLE)),
            GuardDialogStyles.PASTEL_GOLD,
            TextDecoration.BOLD
        );

        List<DialogBodyEntry> body = List.of(
            DialogChrome.breadcrumb(t, TranslationKey.HUB_ADMIN_TITLE),
            DialogBodyEntry.icon(Material.COMMAND_BLOCK, Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_ADMIN_HEADER)), GuardDialogStyles.SOFT_GRAY))
        );

        List<DialogButton> actions = new ArrayList<>();
        actions.add(new DialogButton(
            "config",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_CONFIG)), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_CONFIG_TIP)), GuardDialogStyles.DARK_GRAY),
            p -> ConfigEditorDialog.show(plugin, p, DialogOrigin.ADMIN_MENU)
        ));

        actions.add(new DialogButton(
            "logging",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_LOGGING)), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_LOGGING_TIP)), GuardDialogStyles.DARK_GRAY),
            p -> LoggingMenuDialog.show(plugin, p, DialogOrigin.ADMIN_MENU)
        ));

        actions.add(new DialogButton(
            "worlds",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_WORLDS)), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_WORLDS_TIP)), GuardDialogStyles.DARK_GRAY),
            p -> WorldsMenuDialog.show(plugin, p, DialogOrigin.ADMIN_MENU)
        ));

        actions.add(new DialogButton(
            "antixray",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_ANTIXRAY)), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_ANTIXRAY_TIP)), GuardDialogStyles.DARK_GRAY),
            p -> AntiXrayMenuDialog.show(plugin, p, DialogOrigin.ADMIN_MENU)
        ));

        actions.add(new DialogButton(
            "blacklist",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_BLACKLIST)), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_BLACKLIST_TIP)), GuardDialogStyles.DARK_GRAY),
            p -> BlacklistMenuDialog.show(plugin, p, DialogOrigin.ADMIN_MENU)
        ));

        if (plugin.guardConfig() != null && plugin.guardConfig().pranksEnabled()) {
            actions.add(new DialogButton(
                "pranks",
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_PRANKS)), GuardDialogStyles.GOLD_ACCENT),
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_PRANKS_TIP)), GuardDialogStyles.DARK_GRAY),
                p -> PrankDialog.show(plugin, p, DialogOrigin.ADMIN_MENU)
            ));
        }

        if (plugin.modules() != null && plugin.modules().isEnabled("debug") && Permissions.ADMIN_OWNER.has(player, plugin)) {
            actions.add(new DialogButton(
                "debug",
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_DEBUG)), GuardDialogStyles.GOLD_ACCENT),
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_DEBUG_TIP)), GuardDialogStyles.DARK_GRAY),
                p -> {
                    bridge.closeDialog(p);
                    p.performCommand("zg debug run");
                }
            ));
        }

        actions.add(new DialogButton(
            "languages",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_LANGUAGES)), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_LANGUAGES_TIP)), GuardDialogStyles.DARK_GRAY),
            p -> LanguageMenuDialog.show(plugin, p, DialogOrigin.ADMIN_MENU)
        ));

        actions.add(new DialogButton(
            "messages",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.MENU_DELIVERY_TITLE)), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.MENU_DELIVERY_TIP)), GuardDialogStyles.DARK_GRAY),
            p -> MessageDeliveryDialog.show(plugin, p, DialogOrigin.ADMIN_MENU)
        ));

        actions.add(new DialogButton(
            "integrations",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_INTEGRATIONS)), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_INTEGRATIONS_TIP)), GuardDialogStyles.DARK_GRAY),
            p -> IntegrationsMenuDialog.show(plugin, p, DialogOrigin.ADMIN_MENU)
        ));

        if (Permissions.ADMIN_OWNER.has(player, plugin)) {
            actions.add(ConfigEditorDialog.confirmed(plugin, p0 -> show(plugin, p0, backOrigin), new DialogButton(
                "reload",
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_RELOAD)), GuardDialogStyles.PASTEL_MINT),
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_RELOAD_TIP)), GuardDialogStyles.DARK_GRAY),
                p -> {
                    long took = plugin.reloadAll();
                    Messages.send(p, t, TranslationKey.CMD_RELOADED, took);
                    show(plugin, p, backOrigin);
                }
            )));
        }

        actions.add(new DialogButton(
            "modules",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_MODULES)), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_MODULES_TIP)), GuardDialogStyles.DARK_GRAY),
            p -> ModulesDialog.show(plugin, p, DialogOrigin.ADMIN_MENU)
        ));

        actions.add(new DialogButton(
            "about",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_ABOUT)), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_CLICK_TO_OPEN)), GuardDialogStyles.DARK_GRAY),
            p -> AboutDialog.show(plugin, p, DialogOrigin.ADMIN_MENU)
        ));

        BlockProtLink bp = BlockProtLink.of(plugin);
        boolean nexus = dev.zellys.guard.link.NexusLink.present();
        if (!Permissions.ADMIN_T1.has(player, plugin)) {
            actions.removeIf(button -> TIER_ONE_ENTRIES.contains(button.id()));
        }

        if (bp.shouldShowEntry()) {
            actions.add(new DialogButton(
                "blockprot",
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_BLOCKPROT)), GuardDialogStyles.GOLD_ACCENT),
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_BLOCKPROT_ADMIN_TIP)), GuardDialogStyles.DARK_GRAY),
                p -> {
                    bridge.closeDialog(p);
                    bp.openAdminMenu(p);
                }
            ));
        }

        if (nexus) {
            actions.add(new DialogButton(
                "nexus",
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_NEXUS_LINK)), GuardDialogStyles.GOLD_ACCENT),
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_NEXUS_LINK_TIP)), GuardDialogStyles.DARK_GRAY),
                p -> {
                    dev.zellys.guard.link.MenuOriginLink.mark(p, "zg");
                    bridge.closeDialog(p);
                    p.performCommand("zn admin");
                }
            ));
        }

        if (Permissions.ADMIN_OWNER.has(player, plugin)) {
            actions.add(new DialogButton(
                "player_data",
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.PRIVACY_TITLE)), GuardDialogStyles.GOLD_ACCENT),
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.PRIVACY_HUB_TIP)), GuardDialogStyles.DARK_GRAY),
                p -> PrivacyDialog.show(plugin, p, backOrigin)
            ));
        }

        DialogButton exit = DialogNavigation.backButton(plugin, backOrigin, p -> {
            if (backOrigin == DialogOrigin.ROOT_MENU) {
                MenuOpener.openUserMenu(plugin, p);
            } else {
                bridge.closeDialog(p);
            }
        });

        List<DialogButton> grouped = DialogChrome.grouped(actions, t,
            DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_SETUP, "config", "modules", "languages", "messages", "integrations", "logging"),
            DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_PROTECTION, "worlds", "antixray", "blacklist", "pranks"),
            DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_MAINTENANCE, "reload", "debug", "about"),
            DialogChrome.Group.of(TranslationKey.HUB_CONNECTED_SECTION, "blockprot", "nexus"));
        bridge.showMultiAction(player, title, body, grouped, exit, 2);
    }
}
