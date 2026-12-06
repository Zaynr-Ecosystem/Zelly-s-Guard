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
import org.jetbrains.annotations.NotNull;

public record DialogTextField(
    @NotNull String key,
    @NotNull Component label,
    @NotNull String initialValue,
    int maxLength,
    int width,
    @NotNull String confirmLabel,
    int lines,
    boolean locked
) {
    public static final int DEFAULT_WIDTH = 200;
    public static final String DEFAULT_CONFIRM = "Save";

    public DialogTextField {
        if (maxLength <= 0) {
            maxLength = 32;
        }
        // Paper rejects an initial value longer than the limit; a long stored value must still open.
        maxLength = Math.max(maxLength, initialValue.length());
        if (width <= 0) {
            width = DEFAULT_WIDTH;
        }
        if (lines <= 0) {
            lines = 1;
        }
    }

    public DialogTextField(@NotNull String key, @NotNull Component label, @NotNull String initialValue, int maxLength,
            int width, @NotNull String confirmLabel) {
        this(key, label, initialValue, maxLength, width, confirmLabel, 1);
    }

    public DialogTextField(@NotNull String key, @NotNull Component label, @NotNull String initialValue, int maxLength,
            int width, @NotNull String confirmLabel, int lines) {
        this(key, label, initialValue, maxLength, width, confirmLabel, lines, false);
    }

    /** Escape does not close the screen: for passwords and verification codes, which only Back leaves. */
    public @NotNull DialogTextField asLocked() {
        return new DialogTextField(key, label, initialValue, maxLength, width, confirmLabel, lines, true);
    }

    public DialogTextField(@NotNull String key, @NotNull String label, @NotNull String initialValue, int maxLength) {
        this(key, Component.text(label), initialValue, maxLength, DEFAULT_WIDTH, DEFAULT_CONFIRM);
    }

    public DialogTextField(@NotNull String key, @NotNull Component label, @NotNull String initialValue, int maxLength) {
        this(key, label, initialValue, maxLength, DEFAULT_WIDTH, DEFAULT_CONFIRM);
    }

    public static @NotNull DialogTextField of(@NotNull String key, @NotNull Component label, @NotNull String initialValue) {
        return new DialogTextField(key, label, initialValue, 32, DEFAULT_WIDTH, DEFAULT_CONFIRM);
    }

    public static @NotNull DialogTextField of(
        @NotNull String key,
        @NotNull Component label,
        @NotNull String initialValue,
        @NotNull String confirmLabel
    ) {
        return new DialogTextField(key, label, initialValue, 32, DEFAULT_WIDTH, confirmLabel);
    }
}
