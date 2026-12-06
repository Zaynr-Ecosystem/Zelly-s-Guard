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
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public record DialogBodyEntry(
    @Nullable Component text,
    @Nullable ItemStack item,
    @Nullable Material icon
) {
    public static @NotNull DialogBodyEntry text(@NotNull Component text) {
        return new DialogBodyEntry(text, null, null);
    }

    public static @NotNull DialogBodyEntry item(@NotNull ItemStack item) {
        return new DialogBodyEntry(null, item, null);
    }

    public static @NotNull DialogBodyEntry icon(@NotNull Material icon, @NotNull Component description) {
        return new DialogBodyEntry(description, null, icon);
    }
}
