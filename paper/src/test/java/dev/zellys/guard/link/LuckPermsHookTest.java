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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class LuckPermsHookTest {

    @Test
    @DisplayName("LuckPermsHook returns safe fallbacks when uninitialized")
    void testGracefulFallbacks() {
        assertFalse(LuckPermsHook.isAvailable());
        assertEquals("default", LuckPermsHook.getPrimaryGroup(null));
        assertEquals(15, LuckPermsHook.getMetaInt(null, "guard.stones.max", 15));
    }
}
