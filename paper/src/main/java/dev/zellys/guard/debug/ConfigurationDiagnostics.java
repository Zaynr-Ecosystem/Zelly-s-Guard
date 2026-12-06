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

public final class ConfigurationDiagnostics implements DiagnosticGroup {
    @Override
    public String id() {
        return "configuration";
    }

    @Override
    public List<DiagnosticResult> run(ZellysGuard plugin) {
        List<DiagnosticResult> r = new ArrayList<>();
        if (plugin.guardConfig() != null) {
            r.add(DiagnosticResult.pass(id(), "guard_config_loaded"));
            r.add(DiagnosticResult.pass(id(), "storage_type_" + plugin.guardConfig().storageType()));
        } else {
            r.add(DiagnosticResult.fail(id(), "guard_config_loaded", "guardConfig is null"));
        }
        return r;
    }
}
