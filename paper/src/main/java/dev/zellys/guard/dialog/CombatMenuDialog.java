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
import dev.zellys.guard.combat.CombatManager;
import dev.zellys.guard.combat.CombatModule;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.pvp.PvPManager;
import dev.zellys.guard.pvp.PvPModule;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class CombatMenuDialog {
    private CombatMenuDialog() {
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
        Component title = Component.text(
                GuardDialogStyles.stripColor(t.get(TranslationKey.COMBAT_MENU_TITLE)),
                GuardDialogStyles.PASTEL_GOLD,
                TextDecoration.BOLD
        );

        PvPManager pvpMgr = null;
        if (plugin.modules() != null && plugin.modules().get("pvp").orElse(null) instanceof PvPModule pm) {
            pvpMgr = pm.manager();
        }
        boolean pvpEnabled = pvpMgr == null || pvpMgr.isPvPEnabled(player.getUniqueId());

        CombatManager combatMgr = null;
        if (plugin.modules() != null && plugin.modules().get("combat").orElse(null) instanceof CombatModule cm) {
            combatMgr = cm.manager();
        }
        boolean tagged = combatMgr != null && combatMgr.isTagged(player);

        boolean colorblind = plugin.guardConfig() != null && plugin.guardConfig().colorblindDefault();
        Component pvpIndicator = GuardDialogStyles.indicator(pvpEnabled, colorblind);
        String stateWord = pvpEnabled ? t.get(TranslationKey.STATE_ENABLED) : t.get(TranslationKey.STATE_DISABLED);

        List<DialogBodyEntry> body = List.of(
                DialogChrome.breadcrumb(t, TranslationKey.HUB_COMBAT),
                DialogBodyEntry.icon(Material.IRON_SWORD, Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.COMBAT_MENU_HEADER)), GuardDialogStyles.SOFT_GRAY)),
                DialogBodyEntry.text(pvpIndicator.append(Component.text(" " + GuardDialogStyles.stripColor(t.get(TranslationKey.PVP_STATUS, stateWord)), pvpEnabled ? GuardDialogStyles.PASTEL_MINT : GuardDialogStyles.PASTEL_CORAL)))
        );

        List<DialogButton> actions = new ArrayList<>();
        actions.add(new DialogButton(
                "toggle_pvp",
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.COMBAT_MENU_TOGGLE)) + ": " + stateWord,
                        pvpEnabled ? GuardDialogStyles.PASTEL_MINT : GuardDialogStyles.PASTEL_CORAL),
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.COMBAT_MENU_TOGGLE_TIP)), GuardDialogStyles.DARK_GRAY),
                p -> {
                    p.performCommand("zg pvp " + (pvpEnabled ? "off" : "on"));
                    show(plugin, p, backOrigin);
                }
        ));

        int newbieMinutes = plugin.guardConfig() == null ? 0 : plugin.guardConfig().pvpNewbieProtectionMinutes();
        dev.zellys.guard.pvp.PvPManager pvpManager = plugin.modules() == null ? null : plugin.modules().get("pvp")
                .filter(dev.zellys.guard.pvp.PvPModule.class::isInstance).map(m -> ((dev.zellys.guard.pvp.PvPModule) m).manager()).orElse(null);
        long newbieLeft = pvpManager == null ? 0 : pvpManager.newbieMinutesLeft(player, newbieMinutes);
        if (newbieLeft > 0) {
            actions.add(new DialogButton(
                    "newbie_off",
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.COMBAT_MENU_NEWBIE_OFF, newbieLeft)), GuardDialogStyles.PASTEL_CORAL),
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.COMBAT_MENU_NEWBIE_OFF_TIP)), GuardDialogStyles.DARK_GRAY),
                    p -> {
                        p.performCommand("zg pvp newbie off");
                        show(plugin, p, backOrigin);
                    }
            ));
        }

        actions.add(new DialogButton(
                "status",
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.COMBAT_MENU_STATUS)), GuardDialogStyles.GOLD_ACCENT),
                Component.text(tagged ? GuardDialogStyles.stripColor(t.get(TranslationKey.COMBAT_MENU_HEADER)) : GuardDialogStyles.stripColor(t.get(TranslationKey.STATE_DISABLED)), GuardDialogStyles.DARK_GRAY),
                p -> p.performCommand("zg pvp status")
        ));

        if (dev.zellys.guard.Permissions.ADMIN.has(player, plugin)) {
            actions.add(DialogChrome.settingsButton(plugin, "combat", DialogOrigin.COMBAT, () -> show(plugin, player, backOrigin)));
        }

        DialogButton exit = DialogNavigation.backButton(plugin, backOrigin, null);

        bridge.showMultiAction(player, title, body, DialogChrome.grouped(actions, t,
            DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_OVERVIEW, "status"),
            DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_USE, "toggle_pvp", "newbie_off")), exit, 2);
    }
}
