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
package dev.zellys.guard.common.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

public final class WorldProfileTest {

    @Test
    void defaultProfileHasSensibleValues() {
        WorldProfile profile = WorldProfile.defaultProfile("world");
        assertEquals("world", profile.worldName());
        assertEquals("world", profile.alias());
        assertTrue(profile.enabled());
        assertTrue(profile.pvp());
        assertTrue(profile.explosions());
        assertTrue(profile.mobSpawning());
        assertEquals("", profile.difficulty());
    }

    @Test
    void toMapSerializesAllKeyFields() {
        WorldProfile profile = WorldProfile.defaultProfile("world_pvp");
        Map<String, Object> map = profile.toMap();
        assertNotNull(map);
        assertEquals("world_pvp", map.get("world"));
        assertEquals("world_pvp", map.get("alias"));
        assertEquals(true, map.get("explosions"));
        assertEquals(true, map.get("pvp"));
    }
}
