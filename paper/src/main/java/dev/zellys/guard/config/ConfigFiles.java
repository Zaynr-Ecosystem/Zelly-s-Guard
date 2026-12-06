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

import dev.zellys.guard.common.config.ConfigCheck;
import dev.zellys.guard.common.config.ConfigEntry;
import dev.zellys.guard.common.config.ConfigSchema;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public final class ConfigFiles {
    /** Every module, in the fixed group order of {@link dev.zellys.guard.common.boot.ModuleGroups}. */
    public static final List<String> MODULES = List.of(
            "integrations", "updater", "debug", "regions", "stones", "claims",
            "blacklist", "logging", "combat", "pvp", "graves", "antixray",
            "database", "worlds").stream()
            .sorted(java.util.Comparator.comparingInt(dev.zellys.guard.common.boot.ModuleGroups::order)).toList();

    private static final List<String> LEGACY_ROOT_KEYS = List.of(
            "use_dialogs",
            "dialogs",
            "gui-mode",
            "gui_mode",
            "commands.register-root-aliases",
            "commands.disabled-root-aliases",
            "prank_inventory",
            "prank.inventory");

    private static final List<String> LEGACY_MODULE_KEYS = List.of(
            "dialogs",
            "gui-mode",
            "gui_mode",
            "commands.register-root-aliases",
            "commands.disabled-root-aliases");

    private final Path dataFolder;
    private final ConfigSchema schema;
    private final Consumer<String> warn;
    private final Consumer<String> info;
    private final Translator translator;

    public ConfigFiles(Path dataFolder, ConfigSchema schema, Consumer<String> warn, Translator translator) {
        this(dataFolder, schema, warn, warn, translator);
    }

    public ConfigFiles(Path dataFolder, ConfigSchema schema, Consumer<String> warn, Consumer<String> info, Translator translator) {
        this.dataFolder = dataFolder;
        this.schema = schema;
        this.warn = warn;
        this.info = info;
        this.translator = translator;
    }

    public static String moduleFile(String module) {
        return ModuleLayout.configPath(module);
    }

    public void mergeAll() {
        JavaPlugin plugin = resolvePlugin();
        List<String> files = schema.entries().stream().map(ConfigEntry::file).distinct().toList();
        migrateRootSections();
        ConfigMigrations.run(dataFolder, this::resolvePath, info, warn);
        List<String> cleanedLegacy = new ArrayList<>();
        for (String file : files) {
            Path resolved = resolvePath(file);
            File f = resolved.toFile();
            if (!f.exists()) {
                copyDefaultResource(plugin, file, resolved);
            }
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(f);
            boolean migrated;
            if ("config.yml".equals(file)) {
                List<String> removed = cleanLegacyKeys(yaml, LEGACY_ROOT_KEYS);
                for (String key : removed) {
                    cleanedLegacy.add(file + ":" + key);
                }
                boolean versionBumped = bumpConfigVersion(yaml);
                migrated = !removed.isEmpty() || versionBumped;
            } else {
                List<String> removed = cleanLegacyKeys(yaml, LEGACY_MODULE_KEYS);
                for (String key : removed) {
                    cleanedLegacy.add(file + ":" + key);
                }
                migrated = !removed.isEmpty();
            }
            List<ConfigEntry> missing = ConfigCheck.missing(schema.forFile(file), yaml.getValues(true));
            if (migrated || !missing.isEmpty()) {
                for (ConfigEntry e : missing) {
                    yaml.set(e.path(), e.def());
                }
                try {
                    yaml.save(f);
                    if (!missing.isEmpty()) {
                        info.accept(translator.get(TranslationKey.CONFIG_ADDED, missing.size(), file));
                    }
                } catch (IOException ex) {
                    warn.accept("Failed to save " + file + ": " + ex.getMessage());
                }
            }
        }
        if (!cleanedLegacy.isEmpty()) {
            info.accept("Cleaned " + cleanedLegacy.size() + " removed legacy config key(s): " + String.join(", ", cleanedLegacy));
        }
    }

    boolean migrateGlobalKeys(YamlConfiguration yaml) {
        List<String> removed = cleanLegacyKeys(yaml, LEGACY_ROOT_KEYS);
        boolean versionBumped = bumpConfigVersion(yaml);
        return !removed.isEmpty() || versionBumped;
    }

    private static boolean bumpConfigVersion(YamlConfiguration yaml) {
        int version = yaml.getInt("config-version", 1);
        if (version >= 3) {
            return false;
        }
        yaml.set("config-version", 3);
        return true;
    }

    private static List<String> cleanLegacyKeys(YamlConfiguration yaml, List<String> candidates) {
        List<String> removed = new ArrayList<>();
        for (String key : candidates) {
            if (yaml.contains(key, true)) {
                yaml.set(key, null);
                removed.add(key);
                pruneEmptyParentSection(yaml, key);
            }
        }
        return removed;
    }

    private static void pruneEmptyParentSection(YamlConfiguration yaml, String key) {
        int dot = key.lastIndexOf('.');
        while (dot > 0) {
            String parentPath = key.substring(0, dot);
            ConfigurationSection section = yaml.getConfigurationSection(parentPath);
            if (section == null || !section.getKeys(false).isEmpty()) {
                break;
            }
            yaml.set(parentPath, null);
            dot = parentPath.lastIndexOf('.');
        }
    }

    public void migrateRootSections() {
        Path root = dataFolder.resolve("config.yml");
        if (!Files.exists(root)) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(root.toFile());
        List<String> migrated = new ArrayList<>();
        for (String module : moduleIds()) {
            ConfigurationSection section = yaml.getConfigurationSection(module);
            Object toggle = yaml.get("modules." + module);
            if (section == null && !(toggle instanceof Boolean)) {
                continue;
            }
            Path target = dataFolder.resolve(moduleFile(module));
            Path legacy = dataFolder.resolve(module + ".yml");
            if (!Files.isRegularFile(target) && Files.exists(legacy)) {
                Path resolved = migrateOrResolve(target, legacy);
                if (!resolved.equals(target)) {
                    warn.accept("Could not prepare " + target + " from " + legacy
                            + "; keeping the " + module + " section in config.yml.");
                    return;
                }
            }
            Map<String, Object> values = new LinkedHashMap<>();
            if (section != null) {
                for (Map.Entry<String, Object> entry : section.getValues(true).entrySet()) {
                    if (!(entry.getValue() instanceof ConfigurationSection)) {
                        values.put(entry.getKey(), entry.getValue());
                    }
                }
            }
            if (!values.containsKey("enabled") && toggle instanceof Boolean enabled) {
                values.put("enabled", enabled);
            }
            if (!values.isEmpty() && !writeSection(module, target, values)) {
                warn.accept("Could not migrate the " + module + " section of config.yml to " + target
                        + "; the section is kept in config.yml.");
                return;
            }
            migrated.add(module);
        }
        if (migrated.isEmpty()) {
            return;
        }
        Path archive = nextRootArchive(root);
        try {
            Files.copy(root, archive);
            if (Files.size(archive) != Files.size(root)) {
                throw new IOException("archived size does not match the source size");
            }
        } catch (IOException e) {
            warn.accept("Could not archive config.yml to " + archive + ": " + e.getMessage()
                    + "; the live file is unchanged.");
            return;
        }
        info.accept("Archived the previous config.yml to " + archive + ".");
        YamlConfiguration live = YamlConfiguration.loadConfiguration(root.toFile());
        live.set("modules", null);
        for (String module : migrated) {
            live.set(module, null);
        }
        try {
            live.save(root.toFile());
            info.accept("Rewrote config.yml without the migrated module sections; config-version and the global keys are unchanged.");
        } catch (IOException e) {
            warn.accept("Could not rewrite config.yml: " + e.getMessage()
                    + "; the archive at " + archive + " keeps the previous content.");
        }
    }

    private boolean writeSection(String module, Path target, Map<String, Object> values) {
        boolean existed = Files.isRegularFile(target);
        YamlConfiguration yaml = existed
                ? YamlConfiguration.loadConfiguration(target.toFile()) : new YamlConfiguration();
        Map<String, Object> written = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            if (!yaml.contains(entry.getKey(), true)) {
                yaml.set(entry.getKey(), entry.getValue());
                written.put(entry.getKey(), entry.getValue());
            }
        }
        if (written.isEmpty()) {
            info.accept("The module file " + target + " already holds every key of the " + module
                    + " section; leaving it untouched.");
            return true;
        }
        try {
            Files.createDirectories(target.getParent());
            yaml.save(target.toFile());
            YamlConfiguration saved = YamlConfiguration.loadConfiguration(target.toFile());
            for (Map.Entry<String, Object> entry : written.entrySet()) {
                if (!saved.contains(entry.getKey(), true) || !Objects.equals(saved.get(entry.getKey()), entry.getValue())) {
                    throw new IOException("the saved file does not match " + entry.getKey());
                }
            }
            info.accept("Migrated the " + module + " section of config.yml to " + target + ".");
            return true;
        } catch (IOException e) {
            warn.accept("Could not write " + target + ": " + e.getMessage() + ".");
            if (!existed) {
                try {
                    Files.deleteIfExists(target);
                } catch (IOException cleanup) {
                    warn.accept("Could not remove the incomplete copy " + target + ": " + cleanup.getMessage());
                }
            }
            return false;
        }
    }

    private List<String> moduleIds() {
        return schema.entries().stream()
                .map(ConfigEntry::file)
                .map(this::moduleOf)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }

    private Path nextRootArchive(Path root) {
        Path candidate = root.resolveSibling(root.getFileName() + ".migrated-1");
        int suffix = 2;
        while (Files.exists(candidate)) {
            candidate = root.resolveSibling(root.getFileName() + ".migrated-" + suffix);
            suffix++;
        }
        return candidate;
    }

    public Map<String, Object> values(String file) {
        File f = resolvePath(file).toFile();
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(f);
        Map<String, Object> flat = new HashMap<>();
        for (Map.Entry<String, Object> e : yaml.getValues(true).entrySet()) {
            if (!(e.getValue() instanceof org.bukkit.configuration.ConfigurationSection)) {
                flat.put(e.getKey(), e.getValue());
            }
        }
        ConfigCheck.Resolved resolved = ConfigCheck.resolve(schema.forFile(file), flat);
        for (ConfigCheck.Problem p : resolved.problems()) {
            warn.accept(translator.get(TranslationKey.CONFIG_INVALID, p.entry().path(), file, p.found(), p.entry().def()));
        }
        Map<String, Object> result = new HashMap<>(flat);
        result.putAll(resolved.values());
        return result;
    }

    public void set(ConfigEntry entry, Object value) {
        ConfigCheck.validate(entry, value).ifPresent(reason -> {
            throw new IllegalArgumentException(reason);
        });
        File f = resolvePath(entry.file()).toFile();
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(f);
        yaml.set(entry.path(), ConfigCheck.coerce(entry, value));
        try {
            yaml.save(f);
        } catch (IOException ex) {
            throw new RuntimeException("Failed to save " + entry.file(), ex);
        }
    }

    public Path resolvePath(String file) {
        String module = moduleOf(file);
        if (module == null) {
            return dataFolder.resolve(file);
        }
        return migrateOrResolve(dataFolder.resolve(moduleFile(module)), dataFolder.resolve(module + ".yml"));
    }

    private String moduleOf(String file) {
        if ("database.yml".equals(file)) {
            return "database";
        }
        if ("stones.yml".equals(file)) {
            return "stones";
        }
        if (!file.startsWith("modules/") || !file.endsWith("/config.yml")) {
            return null;
        }
        String middle = file.substring("modules/".length(), file.length() - "/config.yml".length());
        String module = middle.substring(middle.lastIndexOf('/') + 1);
        return module.isEmpty() ? null : module;
    }

    private Path migrateOrResolve(Path target, Path legacy) {
        if (Files.isRegularFile(target)) {
            if (Files.exists(legacy)) {
                warn.accept("Both the legacy file " + legacy + " and the new file " + target + " exist; using " + target + ".");
            }
            return target;
        }
        if (Files.exists(target)) {
            warn.accept("The module file " + target + " is not a regular file; it cannot be used.");
        }
        if (!Files.exists(legacy)) {
            createDirectories(target.getParent());
            return target;
        }
        try {
            Files.createDirectories(target.getParent());
            Files.copy(legacy, target);
            if (Files.size(target) != Files.size(legacy)) {
                throw new IOException("copied size does not match the source size");
            }
            Path migrated = nextMigratedPath(legacy);
            Files.move(legacy, migrated);
            info.accept("Migrated " + legacy + " to " + target + "; the legacy copy is kept at " + migrated + ".");
            return target;
        } catch (IOException e) {
            warn.accept("Could not migrate " + legacy + " to " + target + ": " + e.getMessage() + "; keeping the legacy file.");
            try {
                Files.deleteIfExists(target);
            } catch (IOException cleanup) {
                warn.accept("Could not remove the incomplete copy " + target + ": " + cleanup.getMessage());
            }
            return legacy;
        }
    }

    private Path nextMigratedPath(Path legacy) {
        Path candidate = legacy.resolveSibling(legacy.getFileName() + ".migrated");
        int suffix = 2;
        while (Files.exists(candidate)) {
            candidate = legacy.resolveSibling(legacy.getFileName() + ".migrated-" + suffix);
            suffix++;
        }
        return candidate;
    }

    private void createDirectories(Path path) {
        try {
            Files.createDirectories(path);
        } catch (IOException e) {
            warn.accept("Could not create the directory " + path + ": " + e.getMessage());
        }
    }

    private String getResourcePath(String file) {
        String module = moduleOf(file);
        return module == null ? file : ModuleLayout.resourcePath(module);
    }

    private static JavaPlugin resolvePlugin() {
        try {
            return JavaPlugin.getPlugin(dev.zellys.guard.ZellysGuard.class);
        } catch (IllegalArgumentException | IllegalStateException | NoClassDefFoundError e) {
            return null;
        }
    }

    private void copyDefaultResource(JavaPlugin plugin, String file, Path resolved) {
        String resourcePath = getResourcePath(file);
        ClassLoader loader = plugin != null ? plugin.getClass().getClassLoader() : ConfigFiles.class.getClassLoader();
        String chosen = loader.getResource(resourcePath) != null ? resourcePath : file;
        try (InputStream in = loader.getResourceAsStream(chosen)) {
            if (in == null) {
                return;
            }
            Path parent = resolved.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.copy(in, resolved);
        } catch (IOException e) {
            warn.accept("Failed to copy default " + chosen + ": " + e.getMessage());
        }
    }
}
