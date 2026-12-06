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
package dev.zellys.guard.graves;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.debug.DiagnosticResult;
import dev.zellys.guard.debug.DiagnosticGroup;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.Location;

public class GravesDiagnostics implements DiagnosticGroup {
    @Override
    public String id() {
        return "graves";
    }

    @Override
    public List<DiagnosticResult> run(ZellysGuard plugin) {
        List<DiagnosticResult> results = new ArrayList<>();
        GraveManager manager = new GraveManager();
        UUID player = UUID.randomUUID();
        manager.createGrave(player, new Location(null, 0, 64, 0));
        if (manager.getGraves(player).size() == 1) {
            results.add(DiagnosticResult.pass("graves", "grave_storage"));
        } else {
            results.add(DiagnosticResult.fail("graves", "grave_storage", "failed to record grave"));
        }
        return results;
    }
}
