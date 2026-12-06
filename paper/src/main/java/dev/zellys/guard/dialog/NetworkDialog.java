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
import dev.zellys.guard.network.NetworkCall;
import dev.zellys.guard.network.NetworkReport;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** The outgoing connections of Guard and the switch of each, the screen of {@code /zg data network}. */
public final class NetworkDialog {
    private NetworkDialog() {}

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin backOrigin) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            DialogUnavailable.notify(plugin, player);
            return;
        }
        Translator t = plugin.translator();
        Component title = Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.NETWORK_TITLE)), GuardDialogStyles.PASTEL_GOLD, TextDecoration.BOLD);
        List<DialogBodyEntry> body = new ArrayList<>();
        List<String> lines = NetworkReport.lines(plugin);
        NetworkCall[] calls = NetworkCall.values();
        for (int i = 0; i < calls.length; i++) {
            boolean on = calls[i].configKey() == null || calls[i].enabled(plugin);
            body.add(DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(lines.get(i)),
                    on ? GuardDialogStyles.SOFT_GRAY : GuardDialogStyles.DARK_GRAY)));
        }
        body.add(DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.NETWORK_FOOTER)), GuardDialogStyles.DARK_GRAY)));
        DialogButton exit = DialogNavigation.backButton(plugin, backOrigin, p -> PrivacyDialog.show(plugin, p, backOrigin));
        bridge.showMultiAction(player, title, body, List.of(), exit, 1);
    }
}
