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
package dev.zellys.guard.region;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.debug.DiagnosticResult;
import dev.zellys.guard.common.region.AccessRules;
import dev.zellys.guard.debug.DiagnosticGroup;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class RegionsDiagnostics implements DiagnosticGroup {

    public RegionsDiagnostics() {
    }

    @Override
    public String id() {
        return "regions";
    }

    @Override
    public List<DiagnosticResult> run(ZellysGuard plugin) {
        List<DiagnosticResult> results = new ArrayList<>();

        RegionFlags flags = new RegionFlags();
        flags.set("pvp", "false");
        if (!flags.bool("pvp", true) && flags.bool("missing", true) && !flags.bool("missing", false)) {
            results.add(DiagnosticResult.pass("regions", "flag_resolution"));
        } else {
            results.add(DiagnosticResult.fail("regions", "flag_resolution", flags.all().toString()));
        }

        UUID owner = UUID.randomUUID();
        if (AccessRules.mayBuild(Set.of(owner), Set.of(), owner) && !AccessRules.mayBuild(Set.of(owner), Set.of(), UUID.randomUUID())) {
            results.add(DiagnosticResult.pass("regions", "access_rules"));
        } else {
            results.add(DiagnosticResult.fail("regions", "access_rules", "owner or stranger resolved wrongly"));
        }

        try (Connection connection = plugin.database().connection();
                Statement statement = connection.createStatement();
                ResultSet rs = statement.executeQuery("SELECT COUNT(*) FROM regions")) {
            rs.next();
            results.add(DiagnosticResult.pass("regions", "database_tables"));
        } catch (Exception e) {
            results.add(DiagnosticResult.fail("regions", "database_tables", e.toString()));
        }

        return results;
    }
}