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
package dev.zellys.guard.world;

import dev.zellys.guard.common.world.WorldProfile;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

public final class WorldProfileEditor {
    public enum Result {
        OK, UNKNOWN_PROFILE, UNKNOWN_KEY, BAD_VALUE, BAD_ID, EXISTS, FAILED
    }

    private static final String ROOT = "worlds";
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{1,32}");

    private final File file;

    public WorldProfileEditor(File dataFolder) {
        this.file = dev.zellys.guard.config.ModuleLayout.configFile(dataFolder, "worlds");
    }

    public static boolean validId(String id) {
        return ID.matcher(id).matches();
    }

    public boolean enabled() {
        return YamlConfiguration.loadConfiguration(file).getBoolean("enabled", true);
    }

    public List<String> ids() {
        return ids(YamlConfiguration.loadConfiguration(file));
    }

    public Optional<WorldProfile> profile(String id) {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        return find(yaml, id).map(key -> WorldProfileService.parseProfile(key, yaml.getConfigurationSection(ROOT + "." + key)));
    }

    public Optional<String> profileFor(String world) {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        return ids(yaml).stream().filter(id -> world.equalsIgnoreCase(worldOf(yaml, id))).findFirst();
    }

    public Result setEnabled(boolean enabled) {
        return edit(yaml -> {
            yaml.set("enabled", enabled);
            return Result.OK;
        });
    }

    public Result create(String id, String world) {
        return edit(yaml -> {
            if (!ID.matcher(id).matches()) {
                return Result.BAD_ID;
            }
            if (find(yaml, id).isPresent()) {
                return Result.EXISTS;
            }
            release(yaml, world);
            String path = ROOT + "." + id;
            yaml.set(path + ".enabled", true);
            yaml.set(path + ".world", world);
            yaml.set(path + ".alias", id);
            return Result.OK;
        });
    }

    public Result rename(String id, String newId) {
        return edit(yaml -> {
            Optional<String> key = find(yaml, id);
            if (key.isEmpty()) {
                return Result.UNKNOWN_PROFILE;
            }
            if (!ID.matcher(newId).matches()) {
                return Result.BAD_ID;
            }
            if (find(yaml, newId).isPresent()) {
                return Result.EXISTS;
            }
            ConfigurationSection old = yaml.getConfigurationSection(ROOT + "." + key.get());
            ConfigurationSection copy = yaml.createSection(ROOT + "." + newId);
            old.getValues(true).forEach((path, value) -> {
                if (!(value instanceof ConfigurationSection)) {
                    copy.set(path, value);
                }
            });
            yaml.set(ROOT + "." + key.get(), null);
            return Result.OK;
        });
    }

    public Result delete(String id) {
        return edit(yaml -> {
            Optional<String> key = find(yaml, id);
            key.ifPresent(found -> yaml.set(ROOT + "." + found, null));
            return key.isPresent() ? Result.OK : Result.UNKNOWN_PROFILE;
        });
    }

    public Result set(String id, String path, String raw) {
        return edit(yaml -> {
            Optional<String> key = find(yaml, id);
            if (key.isEmpty()) {
                return Result.UNKNOWN_PROFILE;
            }
            Optional<ProfileField> field = ProfileField.byPath(path);
            if (field.isEmpty()) {
                return Result.UNKNOWN_KEY;
            }
            Optional<Object> value = field.get().parse(raw);
            if (value.isEmpty()) {
                return Result.BAD_VALUE;
            }
            if (field.get() == ProfileField.WORLD) {
                release(yaml, (String) value.get());
            }
            boolean unset = field.get().type() != ProfileField.Type.TEXT && "".equals(value.get());
            yaml.set(ROOT + "." + key.get() + "." + field.get().path(), unset ? null : value.get());
            return Result.OK;
        });
    }

    public Result unassign(String world) {
        return edit(yaml -> {
            release(yaml, world);
            return Result.OK;
        });
    }

    private static void release(YamlConfiguration yaml, String world) {
        if (world.isEmpty()) {
            return;
        }
        for (String id : ids(yaml)) {
            if (world.equalsIgnoreCase(worldOf(yaml, id))) {
                yaml.set(ROOT + "." + id + ".world", "");
            }
        }
    }

    private static String worldOf(YamlConfiguration yaml, String id) {
        return yaml.getString(ROOT + "." + id + ".world", id);
    }

    private static List<String> ids(YamlConfiguration yaml) {
        ConfigurationSection section = yaml.getConfigurationSection(ROOT);
        return section == null ? List.of()
                : section.getKeys(false).stream().filter(section::isConfigurationSection).toList();
    }

    private static Optional<String> find(YamlConfiguration yaml, String id) {
        return ids(yaml).stream().filter(key -> key.equalsIgnoreCase(id)).findFirst();
    }

    private synchronized Result edit(Function<YamlConfiguration, Result> change) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            if (file.exists()) {
                yaml.load(file);
            }
            Result result = change.apply(yaml);
            if (result == Result.OK) {
                yaml.save(file);
            }
            return result;
        } catch (IOException | InvalidConfigurationException e) {
            return Result.FAILED;
        }
    }
}
