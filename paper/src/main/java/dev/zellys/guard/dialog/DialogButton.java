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

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public record DialogButton(
    @NotNull String id,
    @NotNull Component label,
    @Nullable Component tooltip,
    @Nullable DialogClickHandler onClick,
    @Nullable String icon
) {
    /** A button whose picture follows from its id; see {@link DialogIcons}. */
    public DialogButton(@NotNull String id, @NotNull Component label, @Nullable Component tooltip,
                        @Nullable DialogClickHandler onClick) {
        this(id, label, tooltip, onClick, null);
    }

    @FunctionalInterface
    public interface DialogClickHandler {
        void handle(@NotNull Player player);
    }
}
