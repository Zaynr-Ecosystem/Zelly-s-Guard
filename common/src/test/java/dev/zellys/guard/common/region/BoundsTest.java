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
package dev.zellys.guard.common.region;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BoundsTest {

    @Test
    void aroundClampsToWorldHeight() {
        Bounds bounds = Bounds.around(0, 5, 0, 10, 10, 10, 0, 20);
        assertEquals(new Bounds(-10, 0, -10, 10, 15, 10), bounds);
        Bounds top = Bounds.around(0, 18, 0, 10, 10, 10, 0, 20);
        assertEquals(20, top.maxY());
    }

    @Test
    void overlappingAndTouchingBoundsIntersect() {
        Bounds a = new Bounds(0, 0, 0, 10, 10, 10);
        assertTrue(a.intersects(new Bounds(5, 5, 5, 15, 15, 15)));
        assertTrue(a.intersects(new Bounds(10, 10, 10, 20, 20, 20)));
        assertTrue(a.intersects(new Bounds(2, 2, 2, 3, 3, 3)));
    }

    @Test
    void separatedBoundsDoNotIntersectOnAnyAxis() {
        Bounds a = new Bounds(0, 0, 0, 10, 10, 10);
        assertFalse(a.intersects(new Bounds(11, 0, 0, 20, 10, 10)));
        assertFalse(a.intersects(new Bounds(0, 11, 0, 10, 20, 10)));
        assertFalse(a.intersects(new Bounds(0, 0, 11, 10, 10, 20)));
    }

    @Test
    void containsIsInclusive() {
        Bounds a = new Bounds(0, 0, 0, 10, 10, 10);
        assertTrue(a.contains(0, 0, 0));
        assertTrue(a.contains(10, 10, 10));
        assertFalse(a.contains(11, 5, 5));
    }
}