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

package dev.zellys.guard.pvp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

final class NewbieProtectionTest {
    @Test
    void protectionCountsWholeMinutesFromTheFirstJoinAndIsOffAtZero() {
        long first = 1_000_000L;
        assertEquals(10, PvPManager.newbieMinutesLeft(first, first, 10));
        assertEquals(1, PvPManager.newbieMinutesLeft(first, first + 9 * 60_000L + 1, 10));
        assertEquals(0, PvPManager.newbieMinutesLeft(first, first + 10 * 60_000L, 10));
        assertEquals(0, PvPManager.newbieMinutesLeft(first, first, 0));
        assertEquals(0, PvPManager.newbieMinutesLeft(0L, first, 10));
    }
}
