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
package dev.zellys.guard.boot;

import dev.zellys.guard.ZellysGuard;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * UPD-1: every class and method Guard reaches by name is resolved once at boot. A missing one is reported on one stable
 * console line that the Paper boot gate fails on ({@code [reflection-check] FAILED}), instead of a feature that
 * silently does nothing. Probes of an optional plugin run only when that plugin is enabled.
 */
public final class ReflectionCheck {
    /** One method to resolve: its name and the class names of its parameters. */
    record Call(String name, String... params) {
    }

    /** One class Guard loads by name, the methods it calls on it, and the plugin that must be enabled ("" = always). */
    record Probe(String plugin, String type, List<Call> calls) {
    }

    static final List<Probe> PROBES = List.of(
            new Probe("", "io.papermc.paper.dialog.Dialog", List.of()),
            new Probe("Vault", "net.milkbowl.vault.economy.Economy", List.of(
                    new Call("has", "org.bukkit.OfflinePlayer", "double"),
                    new Call("withdrawPlayer", "org.bukkit.OfflinePlayer", "double"))),
            new Probe("Vault", "net.milkbowl.vault.economy.EconomyResponse", List.of(new Call("transactionSuccess"))),
            new Probe("LuckPerms", "net.luckperms.api.LuckPerms", List.of(new Call("getUserManager"), new Call("getContextManager"))),
            new Probe("LuckPerms", "net.luckperms.api.model.user.UserManager", List.of(new Call("getUser", "java.util.UUID"))),
            new Probe("LuckPerms", "net.luckperms.api.model.user.User", List.of(new Call("getCachedData"), new Call("getPrimaryGroup"))),
            new Probe("LuckPerms", "net.luckperms.api.cacheddata.CachedDataManager", List.of(new Call("getMetaData"))),
            new Probe("LuckPerms", "net.luckperms.api.cacheddata.CachedMetaData", List.of(new Call("getMetaValue", "java.lang.String"))),
            new Probe("LuckPerms", "net.luckperms.api.context.ContextConsumer", List.of(new Call("accept", "java.lang.String", "java.lang.String"))),
            new Probe("LuckPerms", "net.luckperms.api.context.ContextManager",
                    List.of(new Call("registerCalculator", "net.luckperms.api.context.ContextCalculator"))),
            new Probe("ViaVersion", "com.viaversion.viaversion.api.Via", List.of(new Call("getAPI"))),
            new Probe("ViaVersion", "com.viaversion.viaversion.api.ViaAPI", List.of(new Call("getPlayerVersion", "java.util.UUID"))));

    private static final Map<String, Class<?>> PRIMITIVES = Map.of("double", double.class, "int", int.class, "boolean", boolean.class);

    private ReflectionCheck() {
    }

    /** Runs the probes of the installed plugins and logs the one result line. */
    public static void run(ZellysGuard plugin) {
        List<String> problems = problems(plugin.getClass().getClassLoader(), name -> name.isEmpty() || plugin.getServer().getPluginManager().isPluginEnabled(name));
        if (problems.isEmpty()) {
            plugin.getLogger().info("[reflection-check] OK guard");
        } else {
            plugin.getLogger().severe("[reflection-check] FAILED " + String.join("; ", problems));
        }
    }

    static List<String> problems(ClassLoader loader, java.util.function.Predicate<String> installed) {
        return problems(PROBES, loader, installed);
    }

    static List<String> problems(List<Probe> probes, ClassLoader loader, java.util.function.Predicate<String> installed) {
        List<String> problems = new ArrayList<>();
        for (Probe probe : probes) {
            if (installed.test(probe.plugin())) {
                check(probe, loader, problems);
            }
        }
        return problems;
    }

    private static void check(Probe probe, ClassLoader loader, List<String> problems) {
        try {
            Class<?> type = Class.forName(probe.type(), false, loader);
            for (Call call : probe.calls()) {
                Class<?>[] params = new Class<?>[call.params().length];
                for (int i = 0; i < params.length; i++) {
                    Class<?> primitive = PRIMITIVES.get(call.params()[i]);
                    params[i] = primitive != null ? primitive : Class.forName(call.params()[i], false, loader);
                }
                type.getMethod(call.name(), params);
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            problems.add(probe.type() + ": " + e.getClass().getSimpleName() + " " + e.getMessage());
        }
    }
}
