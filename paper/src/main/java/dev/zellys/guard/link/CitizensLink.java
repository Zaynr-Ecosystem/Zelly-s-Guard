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

import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;

public final class CitizensLink {
    private static final String NPC_METADATA = "NPC";

    private CitizensLink() {}

    public static boolean isNpc(@NotNull Entity entity) {
        return entity.hasMetadata(NPC_METADATA);
    }
}
