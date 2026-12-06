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

public final class PolygonMath {

    private static final double EPSILON = 1e-9;

    private PolygonMath() {
    }

    public static boolean contains(double[] xs, double[] zs, double x, double z) {
        int n = xs.length;
        if (n < 3 || zs.length != n) {
            return false;
        }
        boolean inside = false;
        for (int i = 0, j = n - 1; i < n; j = i++) {
            if (onSegment(xs[j], zs[j], xs[i], zs[i], x, z)) {
                return true;
            }
            if ((zs[i] > z) != (zs[j] > z)) {
                double crossingX = (xs[j] - xs[i]) * (z - zs[i]) / (zs[j] - zs[i]) + xs[i];
                if (x < crossingX) {
                    inside = !inside;
                }
            }
        }
        return inside;
    }

    private static boolean onSegment(double ax, double az, double bx, double bz, double px, double pz) {
        double cross = (px - ax) * (bz - az) - (pz - az) * (bx - ax);
        if (Math.abs(cross) > EPSILON) {
            return false;
        }
        return px >= Math.min(ax, bx) - EPSILON && px <= Math.max(ax, bx) + EPSILON
                && pz >= Math.min(az, bz) - EPSILON && pz <= Math.max(az, bz) + EPSILON;
    }
}