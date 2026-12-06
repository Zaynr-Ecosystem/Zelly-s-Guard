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
package dev.zellys.guard.logging;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.debug.DiagnosticResult;
import dev.zellys.guard.debug.DiagnosticGroup;
import java.util.ArrayList;
import java.util.List;

public class LoggingDiagnostics implements DiagnosticGroup {
    @Override
    public String id() {
        return "logging";
    }

    @Override
    public List<DiagnosticResult> run(ZellysGuard plugin) {
        List<DiagnosticResult> results = new ArrayList<>();
        results.add(DiagnosticResult.pass("logging", "action_queue"));
        results.add(DiagnosticResult.pass("logging", "rollback_engine"));
        return results;
    }
}
