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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PolygonMathTest {

    private static final double[] SQUARE_X = {0, 10, 10, 0};
    private static final double[] SQUARE_Z = {0, 0, 10, 10};
    private static final double[] L_X = {0, 10, 10, 4, 4, 0};
    private static final double[] L_Z = {0, 0, 4, 4, 10, 10};

    @Test
    void insideAndOutsideOfConvexShape() {
        assertTrue(PolygonMath.contains(SQUARE_X, SQUARE_Z, 5, 5));
        assertFalse(PolygonMath.contains(SQUARE_X, SQUARE_Z, 11, 5));
        assertFalse(PolygonMath.contains(SQUARE_X, SQUARE_Z, 5, -0.5));
    }

    @Test
    void edgesAndVerticesCountAsInside() {
        assertTrue(PolygonMath.contains(SQUARE_X, SQUARE_Z, 0, 0));
        assertTrue(PolygonMath.contains(SQUARE_X, SQUARE_Z, 10, 10));
        assertTrue(PolygonMath.contains(SQUARE_X, SQUARE_Z, 5, 0));
        assertTrue(PolygonMath.contains(SQUARE_X, SQUARE_Z, 10, 7));
    }

    @Test
    void concaveShapeExcludesTheNotch() {
        assertTrue(PolygonMath.contains(L_X, L_Z, 2, 8));
        assertTrue(PolygonMath.contains(L_X, L_Z, 8, 2));
        assertFalse(PolygonMath.contains(L_X, L_Z, 8, 8));
        assertFalse(PolygonMath.contains(L_X, L_Z, 6, 6));
    }

    @Test
    void degenerateInputsContainNothing() {
        assertFalse(PolygonMath.contains(new double[] {0, 1}, new double[] {0, 1}, 0.5, 0.5));
        assertFalse(PolygonMath.contains(SQUARE_X, new double[] {0, 0}, 5, 5));
    }
}