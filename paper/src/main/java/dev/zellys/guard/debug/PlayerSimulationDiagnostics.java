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
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

public final class PlayerSimulationDiagnostics implements DiagnosticGroup {

    @Override
    public String id() {
        return "player_simulation";
    }

    @Override
    public List<DiagnosticResult> run(ZellysGuard plugin) {
        List<DiagnosticResult> r = new ArrayList<>();
        List<Component> allowedMsgs = new ArrayList<>();
        List<Component> deniedMsgs = new ArrayList<>();

        Player allowedPlayer = createMockPlayer(UUID.randomUUID(), "AllowedTester", true, allowedMsgs);
        Player deniedPlayer = createMockPlayer(UUID.randomUUID(), "DeniedTester", false, deniedMsgs);

        if (plugin.guardCommand() != null) {
            Map<String, Subcommand> subs = plugin.guardCommand().subcommands();
            for (Map.Entry<String, Subcommand> entry : subs.entrySet()) {
                if (!entry.getKey().equals(entry.getValue().name())) continue;
                if ("debug".equalsIgnoreCase(entry.getKey())) continue;
                String name = entry.getKey();
                Subcommand sub = entry.getValue();

                try {
                    allowedMsgs.clear();
                    sub.run(allowedPlayer, new String[]{});
                    r.add(DiagnosticResult.pass(id(), "sim_exec_" + name));
                } catch (Throwable t) {
                    r.add(DiagnosticResult.fail(id(), "sim_exec_" + name, t.getMessage()));
                }

                try {
                    deniedMsgs.clear();
                    sub.run(deniedPlayer, new String[]{});
                    r.add(DiagnosticResult.pass(id(), "sim_deny_" + name));
                } catch (Throwable t) {
                    r.add(DiagnosticResult.fail(id(), "sim_deny_" + name, t.getMessage()));
                }

                try {
                    allowedMsgs.clear();
                    sub.run(allowedPlayer, new String[]{"bad_arg_999", "invalid"});
                    r.add(DiagnosticResult.pass(id(), "sim_bad_args_" + name));
                } catch (Throwable t) {
                    r.add(DiagnosticResult.fail(id(), "sim_bad_args_" + name, t.getMessage()));
                }

                try {
                    List<String> completions = sub.complete(allowedPlayer, new String[]{""});
                    if (completions != null) {
                        r.add(DiagnosticResult.pass(id(), "sim_tab_" + name));
                    } else {
                        r.add(DiagnosticResult.fail(id(), "sim_tab_" + name, "Tab completion returned null"));
                    }
                } catch (Throwable t) {
                    r.add(DiagnosticResult.fail(id(), "sim_tab_" + name, t.getMessage()));
                }
            }
        }
        return r;
    }

    private Player createMockPlayer(UUID uuid, String name, boolean allowAllPerms, List<Component> received) {
        return (Player) Proxy.newProxyInstance(
            Player.class.getClassLoader(),
            new Class<?>[]{Player.class},
            (proxy, method, args) -> {
                String mName = method.getName();
                if ("getName".equals(mName)) return name;
                if ("getUniqueId".equals(mName)) return uuid;
                if ("hasPermission".equals(mName)) return allowAllPerms;
                if ("isOp".equals(mName)) return allowAllPerms;
                if ("sendMessage".equals(mName)) {
                    if (args != null && args.length > 0 && args[0] instanceof Component c) {
                        received.add(c);
                    }
                    return null;
                }
                if ("getWorld".equals(mName)) {
                    return Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
                }
                if ("getLocation".equals(mName)) {
                    return Bukkit.getWorlds().isEmpty() ? new Location(null, 0, 64, 0) : Bukkit.getWorlds().get(0).getSpawnLocation();
                }
                if ("isOnline".equals(mName)) return true;
                if ("isValid".equals(mName)) return true;
                if ("equals".equals(mName)) return proxy == (args != null && args.length > 0 ? args[0] : null);
                if ("hashCode".equals(mName)) return uuid.hashCode();
                if ("toString".equals(mName)) return "MockPlayer[" + name + "]";
                if (method.getReturnType().equals(boolean.class)) return allowAllPerms;
                return defaultValue(method.getReturnType());
            }
        );
    }

    private static Object defaultValue(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        if (type == double.class) return 0.0;
        return null;
    }
}
