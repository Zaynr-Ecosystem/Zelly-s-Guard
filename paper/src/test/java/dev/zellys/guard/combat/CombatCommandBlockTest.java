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

package dev.zellys.guard.combat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.config.GuardConfig;
import org.junit.jupiter.api.Test;

final class CombatCommandBlockTest {
    @Test
    void teleportCommandsAreBlockedWithOrWithoutPluginPrefix() {
        assertTrue(CombatListener.matches("/spawn", GuardConfig.DEFAULT_COMBAT_BLOCKED));
        assertTrue(CombatListener.matches("/essentials:home base", GuardConfig.DEFAULT_COMBAT_BLOCKED));
        assertTrue(CombatListener.matches("/zn warp shop", GuardConfig.DEFAULT_COMBAT_BLOCKED));
        assertFalse(CombatListener.matches("/msg Notch help", GuardConfig.DEFAULT_COMBAT_BLOCKED));
        assertFalse(CombatListener.matches("/zg claim list", GuardConfig.DEFAULT_COMBAT_BLOCKED));
    }
}
