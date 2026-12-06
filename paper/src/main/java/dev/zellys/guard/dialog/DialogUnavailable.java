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
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import org.bukkit.entity.Player;

public final class DialogUnavailable {
    private DialogUnavailable() {
    }

    public static void notify(ZellysGuard plugin, Player player) {
        Messages.send(player, plugin.translator(), dev.zellys.guard.link.ViaVersionLink.supportsDialogs(player)
                ? TranslationKey.CMD_DIALOGS_UNAVAILABLE : TranslationKey.CMD_DIALOGS_OLD_CLIENT);
    }
}
