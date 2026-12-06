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
import dev.zellys.guard.setup.ModulesOverview;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** The modules by group with their state in words and colour; admins also get a button to the config editor. */
public final class ModulesDialog {
    private ModulesDialog() {
    }

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin origin) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            DialogUnavailable.notify(plugin, player);
            return;
        }
        Translator t = plugin.translator();
        List<ModulesOverview.Section> sections = ModulesOverview.sections(t, id -> ModulesOverview.running(plugin, id));
        boolean admin = Permissions.ADMIN.has(player, plugin);
        List<DialogBodyEntry> body = new ArrayList<>();
        body.add(DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(
                t.get(TranslationKey.MODULES_HEADER, ModulesOverview.on(sections), ModulesOverview.total(sections))),
                net.kyori.adventure.text.format.NamedTextColor.GOLD)));
        for (ModulesOverview.Section section : sections) {
            body.add(DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(t.get(section.group().title())),
                    net.kyori.adventure.text.format.NamedTextColor.AQUA, TextDecoration.BOLD)));
            for (ModulesOverview.Row row : section.rows()) {
                String state = GuardDialogStyles.stripColor(t.get(row.on() ? TranslationKey.STATUS_ON : TranslationKey.STATUS_OFF));
                body.add(DialogBodyEntry.text(Component.text("  " + row.title() + ": ", net.kyori.adventure.text.format.NamedTextColor.YELLOW)
                        .append(Component.text(state, row.on() ? net.kyori.adventure.text.format.NamedTextColor.GREEN : net.kyori.adventure.text.format.NamedTextColor.RED, TextDecoration.BOLD))
                        .append(Component.text(" - " + row.description(), net.kyori.adventure.text.format.NamedTextColor.WHITE))));
            }
        }
        body.add(DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(
                t.get(admin ? TranslationKey.MODULES_FOOTER_ADMIN : TranslationKey.MODULES_FOOTER_PLAYER)),
                GuardDialogStyles.SOFT_GRAY)));

        DialogButton exit = DialogNavigation.backButton(plugin, origin, null);
        List<DialogButton> actions = new ArrayList<>();
        if (admin) {
            actions.add(new DialogButton("module_settings",
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.MODULES_CONFIGURE)), GuardDialogStyles.SOFT_BLUE),
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.MODULES_CONFIGURE_TIP)), GuardDialogStyles.DARK_GRAY),
                    p -> ConfigEditorDialog.show(plugin, p, DialogOrigin.NONE)));
        }
        bridge.showMultiAction(player, Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.MODULES_TITLE)),
                GuardDialogStyles.PASTEL_GOLD, TextDecoration.BOLD), body, actions, exit, 1);
    }
}
