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

import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.text.ConsoleLines;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

public final class RecommendedService {
    public static final String CONFIG = "config";
    public static final String MODULES = "modules";
    public static final String ALL = "all";
    private static final String VALUES = "values";

    public static final List<String> MODULE_IDS = List.of(
            "integrations", "updater", "debug", "regions", "stones", "claims",
            "blacklist", "logging", "combat", "pvp", "graves", "antixray",
            "database", "worlds"
    );

    public static final List<String> RECOMMENDED_MODULES = List.of(
            "integrations", "regions", "stones", "claims", "logging",
            "combat", "pvp", "graves", "worlds"
    );

    public static final Map<String, Object> RECOMMENDED_CONFIG = recommendedConfig();

    public static final Map<String, Map<String, Object>> RECOMMENDED_SAFETY = Map.of(
            "claims", Map.of(
                    "default_protection.protected_blocks", true,
                    "block_locks.on_abandon", "keep",
                    "block_locks.queue_unloaded", true),
            "combat", Map.of("punish_disconnect", true));

    public enum Result {
        APPLIED,
        ALREADY,
        UNDONE,
        NOTHING_TO_UNDO,
        UNKNOWN_TARGET,
        FAILED
    }

    private RecommendedService() {
    }

    private static Map<String, Object> recommendedConfig() {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("bedrock_forms", true);
        values.put("setup_notice", true);
        values.put("apply_recommended_on_start", false);
        values.put("admin_tiers.enabled", false);
        values.put("blockprot_recommendation", true);
        return values;
    }

    public static List<String> targets() {
        Set<String> targets = new LinkedHashSet<>();
        targets.add(ALL);
        targets.add(CONFIG);
        targets.add(MODULES);
        targets.addAll(MODULE_IDS);
        return List.copyOf(targets);
    }

    public static boolean isModule(String target) {
        return target != null && MODULE_IDS.contains(target.toLowerCase(Locale.ROOT));
    }

    public static Result apply(Plugin plugin, String target, boolean force) {
        String normalized = normalize(target);
        if (normalized == null) {
            return Result.UNKNOWN_TARGET;
        }
        if (isModule(normalized)) {
            return applyModule(plugin, normalized, force);
        }
        if (CONFIG.equals(normalized)) {
            return applyConfig(plugin, force);
        }
        if (MODULES.equals(normalized)) {
            boolean applied = false;
            for (String module : RECOMMENDED_MODULES) {
                Result result = applyModule(plugin, module, force);
                if (result == Result.FAILED) {
                    return Result.FAILED;
                }
                applied |= result == Result.APPLIED;
            }
            return applied ? Result.APPLIED : Result.ALREADY;
        }
        if (ALL.equals(normalized)) {
            Result config = applyConfig(plugin, force);
            if (config == Result.FAILED) {
                return Result.FAILED;
            }
            Result modules = apply(plugin, MODULES, force);
            if (modules == Result.FAILED) {
                return Result.FAILED;
            }
            return config == Result.APPLIED || modules == Result.APPLIED ? Result.APPLIED : Result.ALREADY;
        }
        return Result.UNKNOWN_TARGET;
    }

    private static Result applyConfig(Plugin plugin, boolean force) {
        YamlConfiguration config = rootConfig(plugin);
        String marker = marker(CONFIG);
        if (config.getBoolean(marker, false) && !force) {
            return Result.ALREADY;
        }
        YamlConfiguration backup = backup(plugin);
        for (Map.Entry<String, Object> entry : RECOMMENDED_CONFIG.entrySet()) {
            if (!backup.contains(CONFIG + "." + entry.getKey())) {
                backup.set(CONFIG + "." + entry.getKey(), config.get(entry.getKey(), entry.getValue()));
            }
            config.set(entry.getKey(), entry.getValue());
        }
        config.set(marker, true);
        if (!save(plugin, config, "config.yml") || !save(plugin, backup, "recommended-backup.yml")) {
            return Result.FAILED;
        }
        plugin.getLogger().info(ConsoleLines.of(plugin, TranslationKey.CONSOLE_RECOMMENDED_APPLIED));
        return Result.APPLIED;
    }

    private static Result applyModule(Plugin plugin, String module, boolean force) {
        YamlConfiguration config = moduleConfig(plugin, module);
        String marker = markerFor(module);
        Map<String, Object> safety = RECOMMENDED_SAFETY.getOrDefault(module, Map.of());
        boolean safe = safety.entrySet().stream()
                .allMatch(entry -> entry.getValue().equals(config.get(entry.getKey(), entry.getValue())));
        if (config.getBoolean("enabled", false) && safe && !force) {
            return Result.ALREADY;
        }
        YamlConfiguration backup = backup(plugin);
        String path = "modules." + module;
        if (!backup.contains(path)) {
            backup.set(path, config.get("enabled", false));
        }
        safety.forEach((key, value) -> {
            String saved = VALUES + "." + module + "." + key;
            if (!backup.contains(saved)) {
                backup.set(saved, config.get(key, value));
            }
            config.set(key, value);
        });
        config.set("enabled", true);
        config.set(marker, true);
        if (!saveModule(plugin, config, module) || !save(plugin, backup, "recommended-backup.yml")) {
            return Result.FAILED;
        }
        plugin.getLogger().info(ConsoleLines.of(plugin, TranslationKey.CONSOLE_RECOMMENDED_MODULE, module));
        return Result.APPLIED;
    }

    public static Result undo(Plugin plugin, String target) {
        String normalized = normalize(target);
        if (normalized == null) {
            return Result.UNKNOWN_TARGET;
        }
        if (isModule(normalized)) {
            return undoModule(plugin, normalized);
        }
        if (CONFIG.equals(normalized)) {
            return undoConfig(plugin);
        }
        if (MODULES.equals(normalized)) {
            boolean restored = false;
            for (String module : RECOMMENDED_MODULES) {
                Result result = undoModule(plugin, module);
                if (result == Result.FAILED) {
                    return Result.FAILED;
                }
                restored |= result == Result.UNDONE;
            }
            return restored ? Result.UNDONE : Result.NOTHING_TO_UNDO;
        }
        if (ALL.equals(normalized)) {
            Result config = undoConfig(plugin);
            if (config == Result.FAILED) {
                return Result.FAILED;
            }
            Result modules = undo(plugin, MODULES);
            if (modules == Result.FAILED) {
                return Result.FAILED;
            }
            return config == Result.UNDONE || modules == Result.UNDONE ? Result.UNDONE : Result.NOTHING_TO_UNDO;
        }
        return Result.UNKNOWN_TARGET;
    }

    private static Result undoConfig(Plugin plugin) {
        YamlConfiguration backup = backup(plugin);
        ConfigurationSection section = backup.getConfigurationSection(CONFIG);
        YamlConfiguration config = rootConfig(plugin);
        String marker = marker(CONFIG);
        if (section == null && !config.getBoolean(marker, false)) {
            return Result.NOTHING_TO_UNDO;
        }
        if (section != null) {
            for (String key : section.getKeys(false)) {
                config.set(key, section.get(key));
            }
        }
        config.set(marker, null);
        backup.set(CONFIG, null);
        if (!save(plugin, config, "config.yml") || !save(plugin, backup, "recommended-backup.yml")) {
            return Result.FAILED;
        }
        plugin.getLogger().info(ConsoleLines.of(plugin, TranslationKey.CONSOLE_RECOMMENDED_RESTORED));
        return Result.UNDONE;
    }

    private static Result undoModule(Plugin plugin, String module) {
        YamlConfiguration backup = backup(plugin);
        String path = MODULES + "." + module;
        YamlConfiguration config = moduleConfig(plugin, module);
        String marker = markerFor(module);
        if (!backup.contains(path) && !config.getBoolean(marker, false)) {
            return Result.NOTHING_TO_UNDO;
        }
        if (backup.contains(path)) {
            config.set("enabled", backup.get(path));
        }
        ConfigurationSection values = backup.getConfigurationSection(VALUES + "." + module);
        if (values != null) {
            values.getValues(true).forEach((key, value) -> {
                if (!(value instanceof ConfigurationSection)) {
                    config.set(key, value);
                }
            });
            backup.set(VALUES + "." + module, null);
        }
        config.set(marker, null);
        backup.set(path, null);
        if (!saveModule(plugin, config, module) || !save(plugin, backup, "recommended-backup.yml")) {
            return Result.FAILED;
        }
        plugin.getLogger().info(ConsoleLines.of(plugin, TranslationKey.CONSOLE_RECOMMENDED_MODULE_RESTORED, module));
        return Result.UNDONE;
    }

    public static boolean applyOnStart(Plugin plugin) {
        YamlConfiguration config = rootConfig(plugin);
        if (!config.getBoolean("apply_recommended_on_start", false)) {
            return false;
        }
        plugin.getLogger().info(ConsoleLines.of(plugin, TranslationKey.CONSOLE_RECOMMENDED_ON_START));
        Result result = apply(plugin, ALL, true);
        if (result == Result.FAILED) {
            plugin.getLogger().warning(ConsoleLines.of(plugin, TranslationKey.CONSOLE_RECOMMENDED_START_FAILED));
            return false;
        }
        config.set("apply_recommended_on_start", false);
        save(plugin, config, "config.yml");
        return true;
    }

    public static boolean setupPending(Plugin plugin) {
        YamlConfiguration config = rootConfig(plugin);
        if (!config.getBoolean("setup_notice", true)) {
            return false;
        }
        if (config.getBoolean(marker(ALL), false)) {
            return false;
        }
        return !disabledModules(plugin).isEmpty();
    }

    public static List<String> disabledModules(Plugin plugin) {
        List<String> disabled = new ArrayList<>();
        for (String module : RECOMMENDED_MODULES) {
            if (!moduleConfig(plugin, module).getBoolean("enabled", false)) {
                disabled.add(module);
            }
        }
        return disabled;
    }

    public static List<String> disabledModulesAll(Plugin plugin) {
        List<String> disabled = new ArrayList<>();
        for (String module : MODULE_IDS) {
            if (!moduleConfig(plugin, module).getBoolean("enabled", false)) {
                disabled.add(module);
            }
        }
        return disabled;
    }

    private static String normalize(String target) {
        if (target == null) {
            return null;
        }
        String normalized = target.trim().toLowerCase(Locale.ROOT);
        return normalized.isEmpty() ? null : normalized;
    }

    public static String marker(String target) {
        return "recommended_" + target + "_applied";
    }

    private static String markerFor(String module) {
        return "recommended_module_" + module + "_applied";
    }

    private static YamlConfiguration rootConfig(Plugin plugin) {
        return YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "config.yml"));
    }

    private static YamlConfiguration moduleConfig(Plugin plugin, String module) {
        File file = ModuleLayout.configFile(plugin.getDataFolder(), module);
        if (!file.exists()) {
            if (plugin.getResource(ModuleLayout.resourcePath(module)) != null) {
                File parent = file.getParentFile();
                if (parent != null) {
                    dev.zellys.guard.storage.Dirs.ensure(parent);
                }
                try (java.io.InputStream in = plugin.getResource(ModuleLayout.resourcePath(module))) {
                    java.nio.file.Files.copy(in, file.toPath());
                } catch (java.io.IOException e) {
                    plugin.getLogger().warning(ConsoleLines.of(plugin, TranslationKey.CONSOLE_RECOMMENDED_DEFAULTS_FAILED, module, e.getMessage()));
                }
            }
        }
        return YamlConfiguration.loadConfiguration(file);
    }

    private static boolean saveModule(Plugin plugin, YamlConfiguration yaml, String module) {
        File file = ModuleLayout.configFile(plugin.getDataFolder(), module);
        File parent = file.getParentFile();
        if (parent != null) {
            dev.zellys.guard.storage.Dirs.ensure(parent);
        }
        try {
            yaml.save(file);
            return true;
        } catch (IOException e) {
            plugin.getLogger().warning(ConsoleLines.of(plugin, TranslationKey.CONSOLE_SAVE_FAILED, module + "/config.yml", e.getMessage()));
            return false;
        }
    }

    private static YamlConfiguration backup(Plugin plugin) {
        return YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "recommended-backup.yml"));
    }

    private static boolean save(Plugin plugin, YamlConfiguration yaml, String name) {
        try {
            yaml.save(new File(plugin.getDataFolder(), name));
            return true;
        } catch (IOException e) {
            plugin.getLogger().warning(ConsoleLines.of(plugin, TranslationKey.CONSOLE_SAVE_FAILED, name, e.getMessage()));
            return false;
        }
    }
}
