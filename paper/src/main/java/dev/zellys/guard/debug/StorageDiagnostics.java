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
package dev.zellys.guard.debug;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.debug.DiagnosticResult;
import java.util.ArrayList;
import java.util.List;

public final class StorageDiagnostics implements DiagnosticGroup {
    @Override
    public String id() {
        return "storage";
    }

    @Override
    public List<DiagnosticResult> run(ZellysGuard plugin) {
        List<DiagnosticResult> r = new ArrayList<>();
        if (plugin.database() != null) {
            try (java.sql.Connection conn = plugin.database().connection()) {
                if (conn != null && !conn.isClosed()) {
                    r.add(DiagnosticResult.pass(id(), "database_connected"));
                } else {
                    r.add(DiagnosticResult.fail(id(), "database_connected", "Database connection is null or closed"));
                }
            } catch (Exception e) {
                r.add(DiagnosticResult.fail(id(), "database_connected", e.getMessage()));
            }
        } else {
            r.add(DiagnosticResult.fail(id(), "database_connected", "Database is null"));
        }
        return r;
    }
}
