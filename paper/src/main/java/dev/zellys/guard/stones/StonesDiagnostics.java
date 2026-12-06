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
package dev.zellys.guard.stones;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.debug.DiagnosticResult;
import dev.zellys.guard.debug.DiagnosticGroup;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;

public class StonesDiagnostics implements DiagnosticGroup {

    @Override
    public String id() {
        return "stones";
    }

    @Override
    public List<DiagnosticResult> run(ZellysGuard plugin) {
        List<DiagnosticResult> results = new ArrayList<>();
        try {
            List<String> invalid = new ArrayList<>();
            StoneSettings settings = StoneSettings.load(plugin.configFiles().values(StoneSchema.FILE),
                    YamlConfiguration.loadConfiguration(StonesModule.file(plugin).toFile()).getConfigurationSection("tiers"),
                    StoneItems::usable, invalid::add);
            results.add(invalid.isEmpty() ? DiagnosticResult.pass("stones", "tiers_valid")
                    : DiagnosticResult.fail("stones", "tiers_valid", String.join(", ", invalid)));
            results.add(settings.maxPerPlayer() >= 1 ? DiagnosticResult.pass("stones", "limits_positive")
                    : DiagnosticResult.fail("stones", "limits_positive", String.valueOf(settings.maxPerPlayer())));
        } catch (RuntimeException e) {
            results.add(DiagnosticResult.fail("stones", "crash", e.toString()));
        }
        return results;
    }
}
