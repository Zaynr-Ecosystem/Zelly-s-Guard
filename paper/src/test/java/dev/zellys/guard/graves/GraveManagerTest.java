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
package dev.zellys.guard.graves;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.bukkit.Location;
import org.junit.jupiter.api.Test;

class GraveManagerTest {
    @Test
    void managesGraveLocations() {
        GraveManager manager = new GraveManager();
        UUID player = UUID.randomUUID();

        assertTrue(manager.getGraves(player).isEmpty());
        Location loc1 = new Location(null, 10, 64, 20);
        Location loc2 = new Location(null, 50, 70, -30);

        manager.createGrave(player, loc1);
        manager.createGrave(player, loc2);

        assertEquals(2, manager.getGraves(player).size());
        assertEquals(10.0, manager.getGraves(player).get(0).getX());
        assertEquals(50.0, manager.getGraves(player).get(1).getX());

        var snapshot = manager.getGraves(player);
        manager.createGrave(player, new Location(null, 80, 64, 90));
        assertEquals(2, snapshot.size());
        assertEquals(3, manager.getGraves(player).size());

        manager.clear(player);
        assertTrue(manager.getGraves(player).isEmpty());
    }
}
