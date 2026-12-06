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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.dialog.GravesMenuDialog;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.Test;

final class GraveBlockAndCompassTest {
    private final World world = (World) Proxy.newProxyInstance(World.class.getClassLoader(), new Class<?>[] {World.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "equals" -> proxy == args[0];
                case "hashCode" -> 7;
                default -> null;
            });

    private GraveManager.Grave grave(List<String> original, long created) {
        return new GraveManager.Grave(UUID.randomUUID(), UUID.randomUUID(), "Owner", new Location(world, 10, 64, 20),
                List.of(), 0, created, null, null, original);
    }

    @Test
    void theGraveOccupiesItsBaseAndHeadOnly() {
        GraveManager.Grave grave = grave(List.of("minecraft:grass_block", "minecraft:air"), 0L);
        assertTrue(grave.occupies(new Location(world, 10, 64, 20)));
        assertTrue(grave.occupies(new Location(world, 10, 65, 20)));
        assertFalse(grave.occupies(new Location(world, 10, 66, 20)));
        assertFalse(grave.occupies(new Location(world, 11, 64, 20)));
        assertFalse(grave(List.of(), 0L).occupies(new Location(world, 10, 64, 20)));
    }

    @Test
    void timeLeftCountsDownAndZeroMinutesNeverExpires() {
        GraveManager.Grave grave = grave(List.of(), 1_000L);
        assertEquals(60_000L, GraveManager.remainingMillis(grave, 1_000L, 1));
        assertEquals(0L, GraveManager.remainingMillis(grave, 999_999L, 1));
        assertEquals(-1L, GraveManager.remainingMillis(grave, 1_000L, 0));
    }

    @Test
    void teleportCooldownBlocksUntilItEnds() {
        GraveManager manager = new GraveManager();
        UUID player = UUID.randomUUID();
        assertEquals(0L, manager.cooldownLeft(player, 0L, 300));
        manager.markTeleport(player, 0L);
        assertEquals(300_000L, manager.cooldownLeft(player, 0L, 300));
        assertEquals(0L, manager.cooldownLeft(player, 300_000L, 300));
        assertEquals(0L, manager.cooldownLeft(player, 1L, 0));
    }

    @Test
    void thePathStopsAtTheGraveOrTheConfiguredLength() {
        Location from = new Location(world, 0, 64, 0);
        assertEquals(10, GravesMenuDialog.pathPoints(from, new Location(world, 10, 64, 0), 48).size());
        assertEquals(5, GravesMenuDialog.pathPoints(from, new Location(world, 100, 64, 0), 5).size());
        assertTrue(GravesMenuDialog.pathPoints(from, from, 48).isEmpty());
    }
}
