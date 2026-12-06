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

import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.text.ConsoleLines;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.bukkit.Server;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.ServicePriority;

/**
 * How the Zaynr plugins hand their boot output to the one that prints the ecosystem block. They live in separate class
 * loaders, so the contract uses JDK types only: a {@link Supplier} of a map, registered as a Bukkit service.
 * {@link #SECTION} holds the plugin's own module lines as legacy-coloured text, {@link #NETWORK} its outgoing calls as
 * tab-separated rows (five cells: call, host, state, what it sends, switch).
 */
public final class EcosystemBoot {
    public static final String SECTION = "section";
    public static final String NETWORK = "network";
    /** Plugin names in the order their sections are printed. */
    private static final List<String> ORDER = List.of("ZellysNexus", "ZellysGuard", "BlockProtReloaded");

    private EcosystemBoot() {
    }

    public static void publish(Plugin plugin, Supplier<Map<String, List<String>>> contribution) {
        plugin.getServer().getServicesManager().register(Supplier.class, contribution, plugin, ServicePriority.Normal);
    }

    /** What every other Zaynr plugin published, by plugin name, in print order. Call it once the server has loaded. */
    public static Map<String, Map<String, List<String>>> collect(Server server, Plugin self) {
        Map<String, Map<String, List<String>>> found = new LinkedHashMap<>();
        for (String name : ORDER) {
            for (RegisteredServiceProvider<Supplier> registration : server.getServicesManager().getRegistrations(Supplier.class)) {
                Plugin owner = registration.getPlugin();
                if (owner.getName().equals(name) && owner.isEnabled()) {
                    found.put(name, read(self, owner, registration.getProvider().get()));
                }
            }
        }
        return found;
    }

    private static Map<String, List<String>> read(Plugin self, Plugin owner, Object value) {
        Map<String, List<String>> out = new LinkedHashMap<>();
        if (!(value instanceof Map<?, ?> map)) {
            self.getLogger().warning(ConsoleLines.of(self, TranslationKey.CONSOLE_BOOT_CONTRIBUTION_IGNORED, owner.getName()));
            return out;
        }
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (entry.getKey() instanceof String key && entry.getValue() instanceof List<?> list) {
                out.put(key, list.stream().filter(String.class::isInstance).map(String.class::cast).toList());
            }
        }
        return out;
    }
}
