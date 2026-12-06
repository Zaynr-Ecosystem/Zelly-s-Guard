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
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class AboutDialog {
    private AboutDialog() {}

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player) {
        show(plugin, player, DialogOrigin.NONE);
    }

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin backOrigin) {
        Translator t = plugin.translator();
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            DialogUnavailable.notify(plugin, player);
            return;
        }

        Component title = Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_ABOUT)), GuardDialogStyles.PASTEL_GOLD, TextDecoration.BOLD);

        List<DialogBodyEntry> body = List.of(
            DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_VERSION, plugin.getPluginMeta().getVersion())), GuardDialogStyles.GOLD_ACCENT)),
            DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.BOOT_TAGLINE)), GuardDialogStyles.SOFT_GRAY)),
            DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.BOOT_PLATFORM)), GuardDialogStyles.DARK_GRAY)),
            DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.BOOT_MOJANG_NOTICE)), GuardDialogStyles.DARK_GRAY))
        );

        DialogButton exit = DialogNavigation.backButton(plugin, backOrigin, null);

        bridge.showMultiAction(player, title, body, List.of(), exit, 1);
    }
}
