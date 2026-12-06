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
package dev.zellys.guard.common.debug;

import java.util.List;

public record DiagnosticSummary(int passed, int failed, int total) {
    public static DiagnosticSummary of(List<DiagnosticResult> results) {
        int pass = 0;
        int fail = 0;
        for (DiagnosticResult r : results) {
            if (r.passed()) pass++;
            else fail++;
        }
        return new DiagnosticSummary(pass, fail, results.size());
    }
}
