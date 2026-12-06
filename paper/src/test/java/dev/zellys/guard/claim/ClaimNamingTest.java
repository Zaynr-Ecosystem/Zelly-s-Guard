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
package dev.zellys.guard.claim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import dev.zellys.guard.region.Cuboid;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionFlags;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.Test;

class ClaimNamingTest {
    private final UUID owner = UUID.randomUUID();

    private Region claim(String name, long created) {
        Set<UUID> owners = ConcurrentHashMap.newKeySet();
        owners.add(owner);
        return new Region(UUID.randomUUID(), name, 5, null, owners, new ConcurrentHashMap<>(),
                new RegionFlags(), new Cuboid(0, -64, 0, 9, 319, 9, null), created, created, null);
    }

    @Test
    void defaultNamesAreNumberedByCreationAndRenameWins() {
        Region first = claim("claim|Zar|50_50", 1L);
        Region second = claim("claim|Zar|-1533_1738", 2L);
        List<Region> all = List.of(second, first);
        assertEquals("Claim of Zar #1", ClaimInfo.label(null, all, first));
        assertEquals("Claim of Zar #2", ClaimInfo.label(null, all, second));
        second.flags().set(ClaimInfo.NAME_FLAG, "Base");
        assertEquals("Base", ClaimInfo.label(null, all, second));
        assertSame(second, ClaimInfo.find(null, ClaimInfo.ownedBy(all, owner), "base"));
        assertSame(first, ClaimInfo.find(null, ClaimInfo.ownedBy(all, owner), "Claim of Zar #1"));
    }

    @Test
    void internalRegionIdsAreNeverShown() {
        assertEquals("Claim of Zar #1", ClaimInfo.shown(null, List.of(), claim("claim|Zar|400_401", 1L)));
        assertEquals("Protected area 4, 4", ClaimInfo.shown(null, List.of(), claim("stone|world|4|64|4", 1L)));
        assertEquals("spawn", ClaimInfo.shown(null, List.of(), claim("spawn", 1L)));
    }

    @Test
    void commandsFindAClaimOrStoneByTheNameTheMenusShow() {
        Region base = claim("claim|Zar|400_401", 1L);
        Region stone = claim("stone|world|4|64|4", 2L);
        List<Region> all = List.of(base, stone, claim("spawn", 3L));
        assertSame(base, ClaimInfo.byShownName(null, all, r -> true, "claim of zar #1"));
        assertSame(stone, ClaimInfo.byShownName(null, all, r -> true, "Protected area 4, 4"));
        assertNull(ClaimInfo.byShownName(null, all, r -> false, "Claim of Zar #1"));
        assertNull(ClaimInfo.byShownName(null, all, r -> true, "spawn"));
    }

    @Test
    void borderColumnsCoverEveryCornerAndEdge() {
        List<double[]> points = ClaimParticles.columns(new Cuboid(0, 0, 0, 9, 10, 9, null), 2);
        assertEquals(22, points.size());
        assertEquals(1, points.stream().filter(p -> p[0] == 10.0 && p[1] == 10.0).count());
    }
}
