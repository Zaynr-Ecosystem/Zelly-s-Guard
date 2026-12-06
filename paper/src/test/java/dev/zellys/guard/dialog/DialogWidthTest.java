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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;

class DialogWidthTest {
    @Test
    void oneWidthPerGridGrowsWithTheLongestLabel() {
        Component home = Component.text("Home");
        assertEquals(220, DialogWidth.uniform(List.of(home), 2, 600, 220, 0));
        Component longer = Component.text("x".repeat(40));
        assertTrue(DialogWidth.uniform(List.of(home, longer), 2, 600, 220, 12) >= DialogWidth.width(longer) + 12);
    }

    @Test
    void theRowNeverOutgrowsTheConfiguredWidth() {
        Component huge = Component.text("x".repeat(200));
        assertEquals(198, DialogWidth.uniform(List.of(huge), 3, 600, 220, 12));
        assertEquals(598, DialogWidth.single(huge, 600));
    }
}
