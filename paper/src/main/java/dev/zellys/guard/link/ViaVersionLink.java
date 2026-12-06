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
package dev.zellys.guard.link;

import java.lang.reflect.Method;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class ViaVersionLink {
    public static final int DIALOG_MIN_PROTOCOL = 771;

    private static volatile Method versionLookup;
    private static volatile boolean lookupFailed;

    private ViaVersionLink() {
    }

    public static boolean supportsDialogs(Player player) {
        int protocol = clientProtocol(player.getUniqueId());
        return protocol < 0 || protocol >= DIALOG_MIN_PROTOCOL;
    }

    public static int clientProtocol(UUID player) {
        if (lookupFailed || Bukkit.getServer() == null || !Bukkit.getPluginManager().isPluginEnabled("ViaVersion")) {
            return -1;
        }
        try {
            Class<?> via = Class.forName("com.viaversion.viaversion.api.Via");
            Object api = via.getMethod("getAPI").invoke(null);
            Method lookup = versionLookup;
            if (lookup == null) {
                lookup = Class.forName("com.viaversion.viaversion.api.ViaAPI").getMethod("getPlayerVersion", UUID.class);
                versionLookup = lookup;
            }
            return ((Number) lookup.invoke(api, player)).intValue();
        } catch (ReflectiveOperationException | ClassCastException incompatible) {
            lookupFailed = true;
            Bukkit.getLogger().warning("[ZellysGuard] ViaVersion is installed but its API could not be read; dialogs are sent to every client.");
            return -1;
        }
    }
}
