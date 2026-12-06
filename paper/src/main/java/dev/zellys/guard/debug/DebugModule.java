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
import dev.zellys.guard.module.GuardModule;

public final class DebugModule implements GuardModule {
    private final ZellysGuard plugin;
    private DebugSuite suite;
    private DebugCommand command;

    public DebugModule(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "debug";
    }

    @Override
    public void enable() {
        suite = new DebugSuite(plugin);
        suite.register(new CoreDiagnostics());
        suite.register(new EnvironmentDiagnostics());
        suite.register(new ConfigurationDiagnostics());
        suite.register(new LocalizationDiagnostics());
        suite.register(new StorageDiagnostics());
        suite.register(new PersistenceDiagnostics());
        suite.register(new ListenersDiagnostics());
        suite.register(new CommandsAndPermissionsDiagnostics());
        suite.register(new UserInterfaceDiagnostics());
        suite.register(new UtilityDiagnostics());
        suite.register(new PlayerSimulationDiagnostics());
        suite.register(new dev.zellys.guard.region.RegionsDiagnostics());
        suite.register(new dev.zellys.guard.stones.StonesDiagnostics());
        suite.register(new dev.zellys.guard.claim.ClaimDiagnostics());
        suite.register(new dev.zellys.guard.logging.LoggingDiagnostics());
        suite.register(new dev.zellys.guard.combat.CombatDiagnostics());
        suite.register(new dev.zellys.guard.pvp.PvPDiagnostics());
        suite.register(new dev.zellys.guard.graves.GravesDiagnostics());
        suite.register(new dev.zellys.guard.antixray.AntiXrayDiagnostics());
        command = new DebugCommand(plugin, suite);
        if (plugin.guardCommand() != null) {
            plugin.guardCommand().register(command);
        }
    }

    public DebugSuite suite() {
        return suite;
    }

    public DebugCommand command() {
        return command;
    }
}
