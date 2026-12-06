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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.common.region.Bounds;
import dev.zellys.guard.region.GlobalRegion;
import dev.zellys.guard.region.Polygon;
import java.util.List;
import org.bukkit.Location;
import org.junit.jupiter.api.Test;

final class ClaimOverlapShapesTest {
    private static Polygon square() {
        return new Polygon(List.of(new Location(null, 0, 0, 0), new Location(null, 20, 0, 0),
                new Location(null, 20, 0, 20), new Location(null, 0, 0, 20)), -64, 320, null);
    }

    @Test
    void aClaimOnAnImportedPolygonIsRefused() {
        assertTrue(ClaimTool.overlaps(square(), null, new Bounds(10, 60, 10, 14, 80, 14)));
    }

    @Test
    void aClaimBesideThePolygonOrOnTheGlobalRegionIsAllowed() {
        assertFalse(ClaimTool.overlaps(square(), null, new Bounds(30, 60, 30, 34, 80, 34)));
        assertFalse(ClaimTool.overlaps(new GlobalRegion(null), null, new Bounds(0, 0, 0, 5, 5, 5)));
    }
}
