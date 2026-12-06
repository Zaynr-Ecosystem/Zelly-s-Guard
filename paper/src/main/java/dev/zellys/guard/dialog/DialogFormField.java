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

public sealed interface DialogFormField {
    @NotNull String key();

    @NotNull Component label();

    record Text(@NotNull String key, @NotNull Component label, @NotNull String initial, int maxLength) implements DialogFormField {
        public Text {
            if (maxLength <= 0) {
                maxLength = 32;
            }
        }
    }

    record Toggle(@NotNull String key, @NotNull Component label, boolean initial) implements DialogFormField {
    }

    record Slider(@NotNull String key, @NotNull Component label, float min, float max, float step, float initial) implements DialogFormField {
        public Slider {
            if (max < min) {
                throw new IllegalArgumentException("slider max below min: " + key);
            }
            if (step <= 0) {
                step = 1f;
            }
            initial = clamp(initial, min, max);
        }

        public float clampValue(float value) {
            return clamp(value, min, max);
        }

        private static float clamp(float value, float min, float max) {
            return Math.max(min, Math.min(max, value));
        }
    }

    record Option(@NotNull String id, @NotNull Component label) {
    }

    record Dropdown(@NotNull String key, @NotNull Component label, @NotNull List<Option> options, @NotNull String initialId) implements DialogFormField {
        public Dropdown {
            if (options.isEmpty()) {
                throw new IllegalArgumentException("dropdown without options: " + key);
            }
            options = List.copyOf(options);
            String requested = initialId;
            if (options.stream().noneMatch(option -> option.id().equals(requested))) {
                initialId = options.get(0).id();
            }
        }

        public int initialIndex() {
            for (int i = 0; i < options.size(); i++) {
                if (options.get(i).id().equals(initialId)) {
                    return i;
                }
            }
            return 0;
        }

        public boolean hasOption(String id) {
            return options.stream().anyMatch(option -> option.id().equals(id));
        }
    }
}
