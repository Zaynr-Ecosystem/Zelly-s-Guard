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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

public record StoneSettings(Map<String, StoneTier> tiers, boolean requireTag, boolean dropOnBreak, int maxPerPlayer) {
    static final int MAX_RADIUS_XZ = 256;
    static final int MAX_RADIUS_Y = 512;

    public static StoneSettings load(Map<String, Object> values, ConfigurationSection section,
            Predicate<Material> isBlock, Consumer<String> invalid) {
        Map<String, StoneTier> tiers = new LinkedHashMap<>();
        if (section != null) {
            for (String id : section.getKeys(false)) {
                StoneTier tier = tier(id, section.getConfigurationSection(id), isBlock);
                if (tier == null || tiers.values().stream().anyMatch(other -> other.material() == tier.material())) {
                    invalid.accept(id);
                } else {
                    tiers.put(id, tier);
                }
            }
        }
        return new StoneSettings(Collections.unmodifiableMap(tiers),
                !Boolean.FALSE.equals(values.get("require_tag")),
                !Boolean.FALSE.equals(values.get("drop_on_break")),
                values.get("max_per_player") instanceof Number limit ? limit.intValue() : 5);
    }

    private static StoneTier tier(String id, ConfigurationSection section, Predicate<Material> isBlock) {
        if (section == null) {
            return null;
        }
        Material material = Material.matchMaterial(section.getString("material", ""));
        List<?> radius = section.getList("radius");
        if (material == null || !isBlock.test(material) || radius == null || radius.size() != 3) {
            return null;
        }
        int x = radius(String.valueOf(radius.get(0)), MAX_RADIUS_XZ);
        int y = radius(String.valueOf(radius.get(1)), MAX_RADIUS_Y);
        int z = radius(String.valueOf(radius.get(2)), MAX_RADIUS_XZ);
        if (x < 0 || y < 0 || z < 0) {
            return null;
        }
        return new StoneTier(id, material, x, y, z, section.getString("name", ""),
                List.copyOf(section.getStringList("lore")), section.getBoolean("glow", true),
                Math.max(0, section.getDouble("price", 0)), section.getString("item_model", ""));
    }

    static int radius(String text, int max) {
        try {
            int value = Integer.parseInt(text.trim());
            return value >= 1 && value <= max ? value : -1;
        } catch (NumberFormatException invalid) {
            return -1;
        }
    }

    public StoneTier tierFor(Material material) {
        return tiers.values().stream().filter(tier -> tier.material() == material).findFirst().orElse(null);
    }
}
