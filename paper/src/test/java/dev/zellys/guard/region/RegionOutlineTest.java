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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.common.translation.Translator;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class RegionOutlineTest {
    @TempDir
    Path tempDir;

    @Test
    void borderTracesEveryEdgeAndStaysBoundedForHugeRegions() {
        List<double[]> small = RegionOutline.border(new Cuboid(0, 0, 0, 9, 10, 4, null));
        assertTrue(small.stream().anyMatch(p -> p[0] == 0 && p[1] == 0));
        assertTrue(small.stream().anyMatch(p -> p[0] == 10 && p[1] == 5));
        assertTrue(small.stream().allMatch(p -> p[0] == 0 || p[0] == 10 || p[1] == 0 || p[1] == 5));
        assertTrue(RegionOutline.border(new Cuboid(0, 0, 0, 9999, 10, 9999, null)).size() <= 420);
    }

    @Test
    void entryTitleNamesClaimsSubdivisionsAndRegions() {
        Translator t = new Translator(tempDir, "en", "missing");
        assertEquals("Alice's claim", RegionListener.displayName(t, region("claim|Alice|0_0")));
        assertEquals("Subdivision of Alice", RegionListener.displayName(t, region("subclaim|Alice|2_2")));
        assertEquals("spawn", RegionListener.displayName(t, region("spawn")));
    }

    private static Region region(String name) {
        return new Region(UUID.randomUUID(), name, 0, null, ConcurrentHashMap.newKeySet(), new ConcurrentHashMap<>(),
                new RegionFlags(), new Cuboid(0, 0, 0, 1, 1, 1, null), 0L, 0L, null);
    }
}
