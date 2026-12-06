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
package dev.zellys.guard.antixray;

import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.text.ConsoleLines;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.module.GuardModule;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.event.HandlerList;

public class AntiXrayModule implements GuardModule {
    public static final String FILE = dev.zellys.guard.config.ConfigFiles.moduleFile("antixray");

    private final ZellysGuard plugin;
    private final AntiXrayListener listener;
    private final AntiXrayCommand command;
    private final SuspicionModel model = new SuspicionModel();
    private volatile Set<Material> trackedOres = EnumSet.noneOf(Material.class);
    private volatile boolean alertStaff = true;
    private volatile int threshold = 10;
    private volatile int minVeins = 3;
    private volatile int windowMinutes = 30;

    public AntiXrayModule(ZellysGuard plugin) {
        this.plugin = plugin;
        this.listener = new AntiXrayListener(plugin, this);
        this.command = new AntiXrayCommand(plugin);
    }

    @Override
    public String id() {
        return "antixray";
    }

    @Override
    public void enable() {
        reload();
        try {
            model.load(dataFile(), System.currentTimeMillis(), windowMillis());
        } catch (java.io.IOException failed) {
            plugin.getLogger().warning(ConsoleLines.of(plugin, TranslationKey.CONSOLE_ANTIXRAY_READ_FAILED, failed.getMessage()));
        }
        Bukkit.getPluginManager().registerEvents(listener, plugin);
        if (plugin.guardCommand() != null) {
            plugin.guardCommand().register(command);
        }
    }

    @Override
    public void disable() {
        HandlerList.unregisterAll(listener);
        try {
            model.save(dataFile());
        } catch (java.io.IOException failed) {
            plugin.getLogger().warning(ConsoleLines.of(plugin, TranslationKey.CONSOLE_ANTIXRAY_SAVE_FAILED, failed.getMessage()));
        }
        model.clear();
    }

    @Override
    public void reload() {
        if (plugin == null || plugin.configFiles() == null) {
            return;
        }
        Map<String, Object> values = plugin.configFiles().values(FILE);
        alertStaff = !(values.get("alert_staff") instanceof Boolean b) || b;
        threshold = values.get("suspicion_threshold") instanceof Number n ? n.intValue() : 10;
        minVeins = values.get("min_veins") instanceof Number n ? n.intValue() : 3;
        windowMinutes = values.get("window_minutes") instanceof Number n ? Math.max(1, n.intValue()) : 30;
        Set<Material> ores = EnumSet.noneOf(Material.class);
        if (values.get("tracked_ores") instanceof List<?> list) {
            for (Object entry : list) {
                Material material = entry == null ? null : Material.matchMaterial(String.valueOf(entry));
                if (material != null && material.isBlock()) {
                    ores.add(material);
                } else if (entry != null) {
                    plugin.getLogger().warning(ConsoleLines.of(plugin, TranslationKey.CONSOLE_ANTIXRAY_UNKNOWN_ORE, dev.zellys.guard.config.ModuleLayout.configPath("antixray"), entry));
                }
            }
        }
        trackedOres = ores;
    }

    private java.nio.file.Path dataFile() {
        return dev.zellys.guard.config.ModuleLayout.dataFile(plugin.getDataFolder(), "antixray", "antixray.txt").toPath();
    }

    public static void erase(java.nio.file.Path file, SuspicionModel live, java.util.UUID player) throws java.io.IOException {
        SuspicionModel model = live;
        if (model == null) {
            if (!java.nio.file.Files.exists(file)) {
                return;
            }
            model = new SuspicionModel();
            model.load(file, System.currentTimeMillis(), Long.MAX_VALUE);
        }
        model.reset(player);
        model.save(file);
    }

    public SuspicionModel model() {
        return model;
    }

    public Set<Material> trackedOres() {
        return trackedOres;
    }

    public boolean alertStaff() {
        return alertStaff;
    }

    public int threshold() {
        return threshold;
    }

    public int minVeins() {
        return minVeins;
    }

    public long windowMillis() {
        return windowMinutes * 60_000L;
    }
}
