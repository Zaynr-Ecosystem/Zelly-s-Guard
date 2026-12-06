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
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import dev.zellys.guard.link.BlockProtLink;
import dev.zellys.guard.menu.MenuOpener;

public final class UserMenuDialog {
    private UserMenuDialog() {}

    private static boolean enabled(ZellysGuard plugin, String... ids) {
        if (plugin.modules() == null) {
            return true;
        }
        for (String id : ids) {
            if (plugin.modules().isEnabled(id)) {
                return true;
            }
        }
        return false;
    }

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player) {
        show(plugin, player, DialogOrigin.NONE);
    }

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin backOrigin) {
        DialogNavigation.forget(player);
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            DialogUnavailable.notify(plugin, player);
            return;
        }

        Translator t = plugin.translator();
        Component title = Component.text(
            GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_USER_TITLE)),
            GuardDialogStyles.PASTEL_GOLD,
            TextDecoration.BOLD
        );

        List<DialogBodyEntry> body = new ArrayList<>(List.of(
            DialogChrome.breadcrumb(t),
            DialogBodyEntry.icon(Material.SHIELD, Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_USER_HEADER)), GuardDialogStyles.SOFT_GRAY))
        ));
        body.addAll(PlacementsDialog.stats(plugin, player));

        List<DialogButton> actions = new ArrayList<>();
        // Only what the player can do with the ENABLED modules; no admin-only entries here.
        if (enabled(plugin, "regions", "claims")) actions.add(new DialogButton(
            "regions",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_REGIONS)), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_REGIONS_TIP)), GuardDialogStyles.DARK_GRAY),
            p -> RegionMenuDialog.show(plugin, p, DialogOrigin.ROOT_MENU)
        ));

        if (enabled(plugin, "regions", "claims", "stones")) actions.add(new DialogButton(
            "placements",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_PLACEMENTS)), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_PLACEMENTS_TIP)), GuardDialogStyles.DARK_GRAY),
            p -> PlacementsDialog.show(plugin, p, DialogOrigin.ROOT_MENU, 0)
        ));

        if (enabled(plugin, "stones")) actions.add(new DialogButton(
            "stones",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_STONES)), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_STONES_TIP)), GuardDialogStyles.DARK_GRAY),
            p -> StonesMenuDialog.show(plugin, p, DialogOrigin.ROOT_MENU)
        ));

        if (enabled(plugin, "graves")) actions.add(new DialogButton(
            "graves",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_GRAVES)), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_GRAVES_TIP)), GuardDialogStyles.DARK_GRAY),
            p -> GravesMenuDialog.show(plugin, p, DialogOrigin.ROOT_MENU)
        ));

        if (enabled(plugin, "combat", "pvp")) actions.add(new DialogButton(
            "combat",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_COMBAT)), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_COMBAT_TIP)), GuardDialogStyles.DARK_GRAY),
            p -> CombatMenuDialog.show(plugin, p, DialogOrigin.ROOT_MENU)
        ));

        if (player.hasPermission(Permissions.MODULES.node())) actions.add(new DialogButton(
            "modules",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_MODULES)), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_MODULES_TIP)), GuardDialogStyles.DARK_GRAY),
            p -> ModulesDialog.show(plugin, p, DialogOrigin.ROOT_MENU)
        ));

        actions.add(new DialogButton(
            "mydata",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.MYDATA_TITLE)), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.MYDATA_TIP)), GuardDialogStyles.DARK_GRAY),
            p -> MyDataDialog.show(plugin, p, DialogOrigin.ROOT_MENU)
        ));

        BlockProtLink bp = BlockProtLink.of(plugin);
        if (bp.shouldShowEntry()) {
            actions.add(new DialogButton(
                "blockprot",
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_BLOCKPROT)), GuardDialogStyles.GOLD_ACCENT),
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_BLOCKPROT_TIP)), GuardDialogStyles.DARK_GRAY),
                p -> {
                    bridge.closeDialog(p);
                    bp.openUserMenu(p);
                }
            ));
        }

        if (Permissions.ADMIN.has(player, plugin)) {
            actions.add(new DialogButton(
                "admin",
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_ADMIN_OPEN)), GuardDialogStyles.PASTEL_CORAL),
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_ADMIN_TIP)), GuardDialogStyles.DARK_GRAY),
                p -> AdminMenuDialog.show(plugin, p, DialogOrigin.ROOT_MENU)
            ));
        }

        if (dev.zellys.guard.link.NexusLink.present()) {
            actions.add(new DialogButton(
                "nexus",
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_NEXUS)), GuardDialogStyles.SOFT_BLUE),
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_NEXUS_TIP)), GuardDialogStyles.DARK_GRAY),
                p -> {
                    bridge.closeDialog(p);
                    dev.zellys.guard.link.MenuOriginLink.mark(p, "zg");
                    p.performCommand("zn");
                }
            ));
        }


        DialogButton exit = DialogNavigation.backButton(plugin, backOrigin, p -> {
            if (backOrigin != DialogOrigin.NONE) {
                DialogState.pop(p);
            } else {
                bridge.closeDialog(p);
            }
        });

        bridge.showMultiAction(player, title, body, DialogChrome.grouped(actions, t,
            DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_PROTECTION, "regions", "placements", "stones", "graves", "combat"),
            DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_OVERVIEW, "modules", "mydata"),
            DialogChrome.Group.of(TranslationKey.HUB_CONNECTED_SECTION, "blockprot", "nexus"),
            DialogChrome.Group.of(TranslationKey.HUB_ADMIN_TITLE, "admin")), exit, 2);
    }
}
