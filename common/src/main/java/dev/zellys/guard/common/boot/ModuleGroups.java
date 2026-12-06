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
package dev.zellys.guard.common.boot;

import dev.zellys.guard.common.translation.TranslationKey;
import java.util.List;

/** The groups Guard's modules are shown under, in one fixed order: console boot list, config menu and module overview. */
public final class ModuleGroups {
    public record Group(String key, TranslationKey title, List<String> ids) {
    }

    public static final List<Group> ALL = List.of(
        new Group("land", TranslationKey.BOOT_GROUP_LAND, List.of("regions", "claims", "stones", "graves")),
        new Group("combat-pvp", TranslationKey.BOOT_GROUP_COMBAT, List.of("combat", "pvp")),
        new Group("world", TranslationKey.BOOT_GROUP_WORLD, List.of("worlds", "antixray", "blacklist")),
        new Group("admin", TranslationKey.BOOT_GROUP_ADMIN, List.of("logging", "integrations", "updater", "debug", "database")));

    public static final Group OTHER = new Group("other", TranslationKey.BOOT_GROUP_OTHER, List.of());

    private ModuleGroups() {
    }

    /** Every module id in the fixed order: group first, then its place in the group. */
    public static List<String> orderedIds() {
        return ALL.stream().flatMap(group -> group.ids().stream()).toList();
    }

    /** The group of a module id; modules not listed fall into "Other". */
    public static Group of(String id) {
        for (Group group : ALL) {
            if (group.ids().contains(id)) {
                return group;
            }
        }
        return OTHER;
    }

    /** Position of a module in the fixed order: group first, then its place in the group. */
    public static int order(String id) {
        int base = 0;
        for (Group group : ALL) {
            int at = group.ids().indexOf(id);
            if (at >= 0) {
                return base + at;
            }
            base += 100;
        }
        return base;
    }
}
