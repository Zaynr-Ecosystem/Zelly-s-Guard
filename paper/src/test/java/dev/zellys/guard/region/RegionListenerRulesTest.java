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
package dev.zellys.guard.region;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.Test;

class RegionListenerRulesTest {
    private static final World WORLD = (World) Proxy.newProxyInstance(World.class.getClassLoader(), new Class<?>[] {World.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "equals" -> proxy == args[0];
                case "hashCode" -> 7;
                case "getName" -> "world";
                default -> null;
            });

    private static Region region(int minX, int maxX) {
        Set<UUID> owners = ConcurrentHashMap.newKeySet();
        owners.add(UUID.randomUUID());
        return new Region(UUID.randomUUID(), "claim|A|" + minX, 5, null, owners, new ConcurrentHashMap<>(), new RegionFlags(),
                new Cuboid(minX, -64, 0, maxX, 319, 10, WORLD), 0L, 0L, null);
    }

    private static Location at(int x) {
        return new Location(WORLD, x, 64, 5);
    }

    @Test
    void liquidsAndPistonsMayNotCrossIntoAnotherArea() {
        RegionManager manager = new RegionManager();
        manager.addRegion(region(0, 10));
        manager.addRegion(region(20, 30));
        RegionListener listener = new RegionListener(manager, () -> null);

        assertTrue(listener.crossesInto(at(-1), at(0)));
        assertTrue(listener.crossesInto(at(10), at(20)));
        assertFalse(listener.crossesInto(at(3), at(4)));
        assertFalse(listener.crossesInto(at(11), at(12)));
        assertFalse(listener.crossesInto(at(10), at(11)));
    }

    @Test
    void deniedFlagsOnlyApplyWhenSetToFalse() {
        RegionManager manager = new RegionManager();
        Region claim = region(0, 10);
        manager.addRegion(claim);
        RegionListener listener = new RegionListener(manager, () -> null);

        assertFalse(listener.flagDenied(at(5), "explosions"));
        claim.flags().set("explosions", "false");
        assertTrue(listener.flagDenied(at(5), "explosions"));
        assertFalse(listener.flagDenied(at(50), "explosions"));
        claim.flags().set("explosions", "true");
        assertFalse(listener.flagDenied(at(5), "explosions"));
    }
}
