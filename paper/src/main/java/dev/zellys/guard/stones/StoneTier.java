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
package dev.zellys.guard.stones;

import java.util.List;
import org.bukkit.Material;

public record StoneTier(String id, Material material, int radiusX, int radiusY, int radiusZ,
        String name, List<String> lore, boolean glow, double price, String itemModel) {

    public int width() {
        return radiusX * 2 + 1;
    }

    public int length() {
        return radiusZ * 2 + 1;
    }
}
