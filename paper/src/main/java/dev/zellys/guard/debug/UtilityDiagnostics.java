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

import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.debug.DiagnosticResult;
import dev.zellys.guard.dialog.GuardDialogStyles;
import java.util.ArrayList;
import java.util.List;

public final class UtilityDiagnostics implements DiagnosticGroup {
    @Override
    public String id() {
        return "utility";
    }

    @Override
    public List<DiagnosticResult> run(ZellysGuard plugin) {
        List<DiagnosticResult> r = new ArrayList<>();
        String stripped = GuardDialogStyles.stripColor("§aHello §bWorld");
        if ("Hello World".equals(stripped)) {
            r.add(DiagnosticResult.pass(id(), "color_stripper"));
        } else {
            r.add(DiagnosticResult.fail(id(), "color_stripper", "Expected 'Hello World', got '" + stripped + "'"));
        }

        if (Permissions.USER.node().equals("zguard.user")) {
            r.add(DiagnosticResult.pass(id(), "permissions_model"));
        } else {
            r.add(DiagnosticResult.fail(id(), "permissions_model", "Invalid base node"));
        }
        return r;
    }
}
