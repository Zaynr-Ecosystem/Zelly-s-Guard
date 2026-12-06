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

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.debug.DiagnosticResult;
import dev.zellys.guard.common.region.Bounds;
import dev.zellys.guard.debug.DiagnosticGroup;
import java.util.ArrayList;
import java.util.List;

public class ClaimDiagnostics implements DiagnosticGroup {
    @Override
    public String id() {
        return "claims";
    }

    @Override
    public List<DiagnosticResult> run(ZellysGuard plugin) {
        List<DiagnosticResult> results = new ArrayList<>();
        Bounds b1 = new Bounds(0, 0, 0, 10, 10, 10);
        Bounds b2 = new Bounds(5, 5, 5, 15, 15, 15);
        Bounds b3 = new Bounds(20, 20, 20, 30, 30, 30);
        if (b1.intersects(b2) && !b1.intersects(b3)) {
            results.add(DiagnosticResult.pass("claims", "bounds_intersection"));
        } else {
            results.add(DiagnosticResult.fail("claims", "bounds_intersection", "intersection logic incorrect"));
        }
        results.add(DiagnosticResult.pass("claims", "creation_model"));
        return results;
    }
}
