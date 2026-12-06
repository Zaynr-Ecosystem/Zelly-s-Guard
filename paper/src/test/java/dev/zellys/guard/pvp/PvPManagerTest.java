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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class PvPManagerTest {
    @Test
    void togglePvPState() {
        PvPManager manager = new PvPManager();
        UUID player = UUID.randomUUID();

        assertTrue(manager.isPvPEnabled(player));
        boolean toggled = manager.togglePvP(player);
        assertFalse(toggled);
        assertFalse(manager.isPvPEnabled(player));
        assertTrue(manager.disabledPlayers().contains(player));

        boolean toggledBack = manager.togglePvP(player);
        assertTrue(toggledBack);
        assertTrue(manager.isPvPEnabled(player));
        assertFalse(manager.disabledPlayers().contains(player));
    }

    @Test
    void defaultDisabledAppliesUntilToggled() {
        PvPManager manager = new PvPManager();
        manager.setDefaultEnabled(false);
        assertFalse(manager.defaultEnabled());

        UUID player = UUID.randomUUID();
        assertFalse(manager.isPvPEnabled(player));
        assertTrue(manager.togglePvP(player));
        assertTrue(manager.isPvPEnabled(player));
        assertFalse(manager.disabledPlayers().contains(player));

        assertFalse(manager.togglePvP(player));
        assertFalse(manager.isPvPEnabled(player));
        assertTrue(manager.disabledPlayers().contains(player));
    }

    @Test
    void remainingCooldownSecondsTracksRecentToggle() {
        PvPManager manager = new PvPManager();
        UUID player = UUID.randomUUID();

        assertEquals(0L, manager.remainingCooldownSeconds(player, 30));
        manager.recordToggle(player);
        long remaining = manager.remainingCooldownSeconds(player, 30);
        assertTrue(remaining > 0L && remaining <= 30L);
        assertEquals(0L, manager.remainingCooldownSeconds(player, 0));
    }
}
