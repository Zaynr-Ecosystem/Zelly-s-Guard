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
package dev.zellys.guard.text;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import org.bukkit.plugin.Plugin;

/** Resolves a console line from the language files, also before the plugin's own translator exists (early boot). */
public final class ConsoleLines {
    private ConsoleLines() {}

    public static String of(Plugin plugin, TranslationKey key, Object... args) {
        Translator translator = plugin instanceof ZellysGuard guard ? guard.translator() : null;
        if (translator == null && plugin != null) {
            translator = new Translator(plugin.getDataFolder().toPath().resolve("lang"), "en", "?");
        }
        return translator == null ? key.key() : translator.get(key, args);
    }
}
