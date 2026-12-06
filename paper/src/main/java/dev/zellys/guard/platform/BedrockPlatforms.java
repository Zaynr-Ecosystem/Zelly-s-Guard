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
package dev.zellys.guard.platform;

import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class BedrockPlatforms {
    private static final String FLOODGATE_PLUGIN = "floodgate";
    private static final String FLOODGATE_IMPLEMENTATION =
        "dev.zellys.guard.platform.FloodgateBedrockPlatform";

    private static volatile @Nullable BedrockPlatform instance;

    private BedrockPlatforms() {
    }

    public static @NotNull BedrockPlatform load(@NotNull Plugin plugin) {
        BedrockPlatform current = instance;
        if (current != null) {
            return current;
        }
        synchronized (BedrockPlatforms.class) {
            current = instance;
            if (current == null) {
                current = probe(plugin);
                instance = current;
            }
        }
        return current;
    }

    private static @NotNull BedrockPlatform probe(@NotNull Plugin plugin) {
        if (!plugin.getServer().getPluginManager().isPluginEnabled(FLOODGATE_PLUGIN)) {
            return new NoopBedrockPlatform();
        }
        try {
            Class<?> type = Class.forName(FLOODGATE_IMPLEMENTATION);
            return (BedrockPlatform) type.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            dev.zellys.guard.link.ApiDrift.record("BedrockPlatforms.probe", failure);
            return new NoopBedrockPlatform();
        }
    }
}
