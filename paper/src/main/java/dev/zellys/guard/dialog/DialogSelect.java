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

import java.util.List;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

public record DialogSelect(@NotNull String key, @NotNull Component label, @NotNull List<Option> options, @NotNull String initial) {
    public record Option(@NotNull String id, @NotNull Component label) {
    }

    public DialogSelect {
        options = List.copyOf(options);
        String wanted = initial;
        if (options.stream().noneMatch(o -> o.id().equals(wanted)) && !options.isEmpty()) {
            initial = options.get(0).id();
        }
    }

    public int initialIndex() {
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).id().equals(initial)) {
                return i;
            }
        }
        return 0;
    }

    public @NotNull String idAt(int index) {
        return index >= 0 && index < options.size() ? options.get(index).id() : initial;
    }

    public @NotNull String valid(String id) {
        return id != null && options.stream().anyMatch(o -> o.id().equals(id)) ? id : initial;
    }
}
