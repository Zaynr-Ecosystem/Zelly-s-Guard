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
package dev.zellys.guard.region;

import java.util.List;
import java.util.function.BiPredicate;

public final class FlagRegistry {
    public record Flag(String id, boolean protectedByDefault) {
        public String configKey() {
            return "default_protection." + id.replace('-', '_');
        }
    }

    public static final List<Flag> FLAGS = List.of(
            new Flag("build", true),
            new Flag("protected-blocks", true),
            new Flag("interact", true),
            new Flag("use", true),
            new Flag("chest-access", true),
            new Flag("pvp", true),
            new Flag("explosions", true),
            new Flag("fire", true),
            new Flag("mob-griefing", true),
            new Flag("mob-spawning", false),
            new Flag("entry", false),
            new Flag("item-drop", false),
            new Flag("item-pickup", false));

    private FlagRegistry() {
    }

    public static List<String> ids() {
        return FLAGS.stream().map(Flag::id).toList();
    }

    public static Flag find(String id) {
        for (Flag flag : FLAGS) {
            if (flag.id().equals(id)) {
                return flag;
            }
        }
        return null;
    }

    public static boolean protectsByDefault(String id, BiPredicate<String, Boolean> config) {
        Flag flag = find(id);
        if (flag == null) {
            return false;
        }
        return config == null ? flag.protectedByDefault() : config.test(flag.configKey(), flag.protectedByDefault());
    }

    public static Object defaultValue(Region region, String id, BiPredicate<String, Boolean> config) {
        if (region == null || find(id) == null || !protectedKind(region)) {
            return null;
        }
        return !protectsByDefault(id, config);
    }

    public static boolean protectedKind(Region region) {
        String name = region.name();
        return name.startsWith("claim|") || name.startsWith("subclaim|") || name.startsWith("stone|");
    }
}
