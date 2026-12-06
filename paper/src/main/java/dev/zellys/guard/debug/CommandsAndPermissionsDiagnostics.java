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
import dev.zellys.guard.command.Subcommand;
import dev.zellys.guard.common.debug.DiagnosticResult;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class CommandsAndPermissionsDiagnostics implements DiagnosticGroup {
    @Override
    public String id() {
        return "commands_permissions";
    }

    @Override
    public List<DiagnosticResult> run(ZellysGuard plugin) {
        List<DiagnosticResult> r = new ArrayList<>();
        if (plugin.guardCommand() == null) {
            r.add(DiagnosticResult.fail(id(), "guard_command_router", "guardCommand router is null"));
            return r;
        }

        Map<String, Subcommand> subs = plugin.guardCommand().subcommands();
        r.add(DiagnosticResult.pass(id(), "commands_count_" + subs.size()));

        File docsFile = new File(plugin.getDataFolder().getParentFile().getParentFile(), "DOCS/COMMANDS.md");
        if (!docsFile.exists()) {
            docsFile = new File("DOCS/COMMANDS.md");
        }
        String docsContent = "";
        if (docsFile.exists()) {
            try {
                docsContent = Files.readString(docsFile.toPath());
            } catch (Exception e) { docsContent = ""; }
        }

        for (Map.Entry<String, Subcommand> entry : subs.entrySet()) {
            String name = entry.getKey();
            Subcommand sub = entry.getValue();
            if (!name.equals(sub.name())) continue;

            if (sub.permission() == null || sub.permission().node() == null || sub.permission().node().isBlank()) {
                r.add(DiagnosticResult.fail(id(), "perm_" + name, "Missing permission node for " + name));
            } else {
                r.add(DiagnosticResult.pass(id(), "perm_" + name));
            }

            if (!docsContent.isEmpty()) {
                if (docsContent.contains("`/zg " + name + "`") || docsContent.contains("/zg " + name)) {
                    r.add(DiagnosticResult.pass(id(), "docs_" + name));
                } else {
                    r.add(DiagnosticResult.fail(id(), "docs_" + name, "Command /zg " + name + " not documented in DOCS/COMMANDS.md"));
                }
            }
        }
        return r;
    }
}
