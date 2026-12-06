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
package dev.zellys.guard.network;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.boot.NetworkTable;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.text.Messages;
import dev.zellys.guard.text.Messages.Tone;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

/** Prints which outgoing calls are on: the boot block table (see {@link #rows}), and {@code /zg data network}. */
public final class NetworkReport {
    private NetworkReport() {
    }

    /** One plain line per call, for the console at boot and for chat. */
    public static @NotNull List<String> lines(@NotNull ZellysGuard plugin) {
        Translator t = plugin.translator();
        List<String> lines = new ArrayList<>();
        for (NetworkCall call : NetworkCall.values()) {
            String state = call.configKey() == null ? t.get(TranslationKey.NETWORK_FIXED)
                    : t.get(call.enabled(plugin) ? TranslationKey.NETWORK_ON : TranslationKey.NETWORK_OFF);
            String key = call.configKey() == null ? t.get(TranslationKey.NETWORK_NO_SWITCH) : call.configKey();
            lines.add(t.get(TranslationKey.NETWORK_LINE, t.raw("network.call." + call.id() + ".name"), call.activeHost(plugin),
                    state, t.raw("network.call." + call.id() + ".sends"), key));
        }
        return lines;
    }

    /** The calls as table rows for the ecosystem boot block. */
    public static @NotNull List<NetworkTable.Row> rows(@NotNull ZellysGuard plugin) {
        Translator t = plugin.translator();
        List<NetworkTable.Row> rows = new ArrayList<>();
        for (NetworkCall call : NetworkCall.values()) {
            String state = call.configKey() == null ? NetworkTable.FIXED : call.enabled(plugin) ? NetworkTable.ON : NetworkTable.OFF;
            String key = call.configKey() == null ? t.get(TranslationKey.NETWORK_NO_SWITCH) : call.configKey();
            rows.add(new NetworkTable.Row("Guard", t.raw("network.call." + call.id() + ".name"), call.activeHost(plugin),
                    state, t.raw("network.call." + call.id() + ".sends"), key));
        }
        return rows;
    }

    public static void send(@NotNull ZellysGuard plugin, @NotNull CommandSender to) {
        Translator t = plugin.translator();
        Messages.send(to, t, TranslationKey.NETWORK_HEADER);
        lines(plugin).forEach(line -> to.sendMessage(Messages.raw(line, Tone.INFO)));
        Messages.send(to, t, TranslationKey.NETWORK_FOOTER);
    }
}
