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

package dev.zellys.guard.command;

import java.util.Collection;
import java.util.Locale;

public final class CommandLabels {
    private CommandLabels() {
    }

    public static int match(String[] parts, Collection<String> labels) {
        for (int i = 0; i < Math.min(2, parts.length); i++) {
            String token = parts[i].toLowerCase(Locale.ROOT);
            token = token.startsWith("/") ? token.substring(1) : token;
            String label = token.substring(token.indexOf(':') + 1);
            if (labels.stream().anyMatch(label::equalsIgnoreCase)) {
                return i;
            }
        }
        return -1;
    }

    public static String[] split(String message) {
        return message.trim().split("\\s+");
    }
}
