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

import dev.zellys.guard.common.translation.TranslationKey;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

public final class StoneConfig {
    public static final List<String> FIELDS = List.of(
            "material", "radius_x", "radius_y", "radius_z", "name", "lore", "glow", "price", "item_model");
    public static final String LINE_BREAK = "|";
    private static final Pattern ID = Pattern.compile("[a-z0-9_]{1,32}");

    private StoneConfig() {
    }

    static void defaults(YamlConfiguration yaml, String id, Material material, List<Integer> radius) {
        String path = "tiers." + id + ".";
        yaml.set(path + "material", material.name());
        yaml.set(path + "radius", radius);
        yaml.set(path + "name", "");
        yaml.set(path + "lore", List.of());
        yaml.set(path + "glow", true);
        yaml.set(path + "price", 0);
    }

    public static TranslationKey set(Path file, String id, String field, String value, Predicate<Material> isBlock)
            throws IOException {
        if (!ID.matcher(id).matches() || "all".equals(id)) {
            return TranslationKey.STONE_EDIT_BAD_ID;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file.toFile());
        String path = "tiers." + id;
        boolean exists = yaml.isConfigurationSection(path);
        if (!exists && !"material".equals(field)) {
            return TranslationKey.STONE_UNKNOWN_NAME;
        }
        String text = value.trim();
        boolean clear = text.isEmpty() || "-".equals(text);
        switch (field) {
            case "material" -> {
                Material material = Material.matchMaterial(text);
                if (material == null || !isBlock.test(material)) {
                    return TranslationKey.STONE_EDIT_INVALID;
                }
                ConfigurationSection tiers = yaml.getConfigurationSection("tiers");
                if (tiers != null && tiers.getKeys(false).stream().anyMatch(other -> !other.equals(id)
                        && Material.matchMaterial(tiers.getString(other + ".material", "")) == material)) {
                    return TranslationKey.STONE_EDIT_DUPLICATE;
                }
                if (exists) {
                    yaml.set(path + ".material", material.name());
                } else {
                    defaults(yaml, id, material, List.of(10, 10, 10));
                }
            }
            case "radius_x", "radius_y", "radius_z" -> {
                int axis = "xyz".indexOf(field.charAt(field.length() - 1));
                int radius = StoneSettings.radius(text, axis == 1 ? StoneSettings.MAX_RADIUS_Y : StoneSettings.MAX_RADIUS_XZ);
                if (radius < 0) {
                    return TranslationKey.STONE_EDIT_INVALID;
                }
                List<Object> radii = new ArrayList<>(yaml.getList(path + ".radius", List.of()));
                while (radii.size() < 3) {
                    radii.add(10);
                }
                radii.set(axis, radius);
                yaml.set(path + ".radius", radii);
            }
            case "name" -> yaml.set(path + ".name", clear ? "" : text);
            case "lore" -> yaml.set(path + ".lore",
                    clear ? List.of() : Arrays.asList(text.split(Pattern.quote(LINE_BREAK))));
            case "glow" -> {
                String flag = text.toLowerCase(Locale.ROOT);
                if (!"true".equals(flag) && !"false".equals(flag)) {
                    return TranslationKey.STONE_EDIT_INVALID;
                }
                yaml.set(path + ".glow", Boolean.parseBoolean(flag));
            }
            case "price" -> {
                double price;
                try {
                    price = Double.parseDouble(text);
                } catch (NumberFormatException invalid) {
                    return TranslationKey.STONE_EDIT_INVALID;
                }
                if (!Double.isFinite(price) || price < 0) {
                    return TranslationKey.STONE_EDIT_INVALID;
                }
                yaml.set(path + ".price", price);
            }
            case "item_model" -> {
                if (!clear && NamespacedKey.fromString(text) == null) {
                    return TranslationKey.STONE_EDIT_INVALID;
                }
                yaml.set(path + ".item_model", clear ? null : text);
            }
            default -> {
                return TranslationKey.STONE_EDIT_INVALID;
            }
        }
        yaml.save(file.toFile());
        return null;
    }

    public static boolean delete(Path file, String id) throws IOException {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file.toFile());
        if (!ID.matcher(id).matches() || !yaml.isConfigurationSection("tiers." + id)) {
            return false;
        }
        yaml.set("tiers." + id, null);
        yaml.save(file.toFile());
        return true;
    }
}
