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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class DiagnosticSummaryTest {
    @Test
    void countsPassAndFail() {
        DiagnosticSummary s = DiagnosticSummary.of(List.of(
                DiagnosticResult.pass("core", "a"),
                DiagnosticResult.fail("core", "b", "boom"),
                DiagnosticResult.pass("core", "c")));
        assertEquals(new DiagnosticSummary(2, 1, 3), s);
    }
}
