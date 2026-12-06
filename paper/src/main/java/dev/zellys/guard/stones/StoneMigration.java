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
package dev.zellys.guard.stones;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;

final class StoneMigration {
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    interface RegionBackup {
        void copyTo(Path folder) throws Exception;
    }

    record Result(int tiers, Path backup) {
    }

    private StoneMigration() {
    }

    static boolean needed(YamlConfiguration yaml) {
        return yaml.contains("stone_block", true) || yaml.isList("tiers");
    }

    static Result run(Path config, Path backups, RegionBackup regions) throws Exception {
        if (!Files.isRegularFile(config)) {
            return null;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(config.toFile());
        if (!needed(yaml)) {
            return null;
        }
        Path backup = backups.resolve("pre-stones_" + STAMP.format(LocalDateTime.now()));
        Files.createDirectories(backup);
        Files.copy(config, backup.resolve("stones-config.yml"));
        regions.copyTo(backup);
        int tiers = convert(yaml);
        yaml.save(config.toFile());
        return new Result(tiers, backup);
    }

    static int convert(YamlConfiguration yaml) {
        Map<Material, String> ids = new LinkedHashMap<>();
        Map<Material, List<Integer>> radii = new LinkedHashMap<>();
        Material first = Material.matchMaterial(yaml.getString("stone_block", ""));
        if (first != null) {
            ids.put(first, "small");
            radii.put(first, List.of(yaml.getInt("radius_x", 10), yaml.getInt("radius_y", 10), yaml.getInt("radius_z", 10)));
        }
        for (String raw : yaml.getStringList("tiers")) {
            String[] parts = raw.trim().split(":");
            Material material = parts.length == 4 ? Material.matchMaterial(parts[0]) : null;
            if (material == null) {
                continue;
            }
            int x = StoneSettings.radius(parts[1], StoneSettings.MAX_RADIUS_XZ);
            int y = StoneSettings.radius(parts[2], StoneSettings.MAX_RADIUS_Y);
            int z = StoneSettings.radius(parts[3], StoneSettings.MAX_RADIUS_XZ);
            if (x < 0 || y < 0 || z < 0) {
                continue;
            }
            ids.putIfAbsent(material, material.name().toLowerCase(Locale.ROOT));
            radii.put(material, List.of(x, y, z));
        }
        for (String key : List.of("stone_block", "radius_x", "radius_y", "radius_z", "tiers")) {
            yaml.set(key, null);
        }
        yaml.createSection("tiers");
        ids.forEach((material, id) -> StoneConfig.defaults(yaml, id, material, radii.get(material)));
        yaml.set("require_tag", true);
        if (!yaml.contains("drop_on_break", true)) {
            yaml.set("drop_on_break", true);
        }
        yaml.set("config_version", 2);
        return ids.size();
    }
}
