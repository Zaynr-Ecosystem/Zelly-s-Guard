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
package dev.zellys.guard.config;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;

public final class EcosystemRecommended {
    public static final String CASCADE_PROPERTY = "zellys.recommended.cascading";

    public enum EcosystemPlugin {
        NEXUS("nexus", "zn", "ZellysNexus"),
        GUARD("guard", "zg", "ZellysGuard"),
        BLOCKPROT_RELOADED("bpr", "bp", "BlockProtReloaded");

        private final String id;
        private final String commandRoot;
        private final String[] bukkitNames;

        EcosystemPlugin(String id, String commandRoot, String... bukkitNames) {
            this.id = id;
            this.commandRoot = commandRoot;
            this.bukkitNames = bukkitNames;
        }

        public String id() {
            return id;
        }

        public String commandRoot() {
            return commandRoot;
        }
    }

    @FunctionalInterface
    public interface InstalledDetector {
        Set<EcosystemPlugin> detect();
    }

    @FunctionalInterface
    public interface CommandDispatcher {
        boolean dispatch(CommandSender sender, String commandLine);
    }

    private EcosystemRecommended() {
    }

    public static boolean isCascadeTarget(String target) {
        if (target == null) {
            return false;
        }
        return switch (target.trim().toLowerCase(Locale.ROOT)) {
            case RecommendedService.ALL, RecommendedService.CONFIG, RecommendedService.MODULES -> true;
            default -> false;
        };
    }

    public static boolean isExternalCascadeActive() {
        return "true".equals(System.getProperty(CASCADE_PROPERTY));
    }

    public static void runWithinCascade(Runnable action) {
        String previous = System.getProperty(CASCADE_PROPERTY);
        System.setProperty(CASCADE_PROPERTY, "true");
        try {
            action.run();
        } finally {
            if (previous == null) {
                System.clearProperty(CASCADE_PROPERTY);
            } else {
                System.setProperty(CASCADE_PROPERTY, previous);
            }
        }
    }

    public static Set<EcosystemPlugin> detectInstalled() {
        EnumSet<EcosystemPlugin> found = EnumSet.of(EcosystemPlugin.GUARD);
        if (Bukkit.getServer() == null) {
            return found;
        }
        PluginManager pm = Bukkit.getPluginManager();
        for (EcosystemPlugin candidate : EcosystemPlugin.values()) {
            for (String name : candidate.bukkitNames) {
                Plugin p = pm.getPlugin(name);
                if (p != null && p.isEnabled()) {
                    found.add(candidate);
                    break;
                }
            }
        }
        return found;
    }

    public static List<String> complete(String[] args, List<String> localTargets) {
        if (args.length == 0) {
            return List.of();
        }
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        if (args.length == 1) {
            List<String> options = new ArrayList<>(localTargets);
            options.add("undo");
            return options.stream().filter(o -> o.startsWith(last)).sorted().toList();
        }
        boolean undo = "undo".equalsIgnoreCase(args[0]);
        if (undo && args.length == 2) {
            return localTargets.stream().filter(o -> o.startsWith(last)).sorted().toList();
        }
        if (!undo && args.length == 2 && "force".startsWith(last)) {
            return List.of("force");
        }
        return List.of();
    }

    public static String buildSiblingCommand(
            EcosystemPlugin sibling,
            boolean undo,
            String target,
            boolean force,
            Set<EcosystemPlugin> installed
    ) {
        String mappedTarget = (sibling == EcosystemPlugin.BLOCKPROT_RELOADED && RecommendedService.MODULES.equals(target))
                ? "blocks"
                : target;
        StringBuilder sb = new StringBuilder();
        sb.append(sibling.commandRoot()).append(" recommended ");
        if (undo) {
            sb.append("undo ");
        }
        sb.append(mappedTarget);
        if (!undo && force) {
            sb.append(" force");
        }
        if (sibling == EcosystemPlugin.NEXUS) {
            List<String> others = installed.stream()
                    .filter(p -> p != EcosystemPlugin.NEXUS)
                    .map(EcosystemPlugin::id)
                    .toList();
            if (!others.isEmpty()) {
                sb.append(" exclude ").append(String.join(" ", others));
            }
        }
        return sb.toString();
    }

    public static CommandSender effectiveSenderFor(EcosystemPlugin sibling, CommandSender caller) {
        if (sibling == EcosystemPlugin.BLOCKPROT_RELOADED
                && Bukkit.getServer() != null
                && !caller.isOp()
                && !caller.hasPermission("block" + "prot.user.admin.owner")) {
            return Bukkit.getConsoleSender();
        }
        return caller;
    }
}
