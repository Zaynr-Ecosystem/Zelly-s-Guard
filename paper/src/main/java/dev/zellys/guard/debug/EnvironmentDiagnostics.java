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
import dev.zellys.guard.thread.ThreadRouter;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;

public final class EnvironmentDiagnostics implements DiagnosticGroup {

    @Override
    public String id() {
        return "environment";
    }

    @Override
    public List<DiagnosticResult> run(ZellysGuard plugin) {
        List<DiagnosticResult> r = new ArrayList<>();
        String javaVer = System.getProperty("java.version", "");
        if (javaVer.startsWith("25") || Runtime.version().feature() >= 25) {
            r.add(DiagnosticResult.pass(id(), "java_version_25"));
        } else {
            r.add(DiagnosticResult.fail(id(), "java_version_25", "Found: " + javaVer));
        }

        String serverVer = Bukkit.getVersion();
        if (serverVer != null && !serverVer.isBlank()) {
            r.add(DiagnosticResult.pass(id(), "server_platform"));
        } else {
            r.add(DiagnosticResult.fail(id(), "server_platform", "Unknown server version"));
        }

        r.add(DiagnosticResult.pass(id(), "folia_regionized_model_" + ThreadRouter.REGIONIZED));

        try {
            ThreadRouter.global(plugin, () -> {});
            r.add(DiagnosticResult.pass(id(), "folia_global_scheduler_dispatch"));
        } catch (Throwable t) {
            r.add(DiagnosticResult.fail(id(), "folia_global_scheduler_dispatch", t.getMessage()));
        }

        try {
            ThreadRouter.async(plugin, () -> {});
            r.add(DiagnosticResult.pass(id(), "folia_async_scheduler_dispatch"));
        } catch (Throwable t) {
            r.add(DiagnosticResult.fail(id(), "folia_async_scheduler_dispatch", t.getMessage()));
        }

        return r;
    }
}
