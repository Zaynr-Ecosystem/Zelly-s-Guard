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
package dev.zellys.guard.setup;

import dev.zellys.guard.common.boot.ModuleGroups;
import dev.zellys.guard.common.translation.Translator;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** The modules by group in the one fixed order, with state and a one-line purpose: the data behind /zg modules and its screen. */
public final class ModulesOverview {
    public record Row(String id, String title, String description, boolean on) {
    }

    public record Section(ModuleGroups.Group group, List<Row> rows) {
    }

    private ModulesOverview() {
    }

    public static List<Section> sections(Translator translator, Predicate<String> enabled) {
        List<Section> sections = new ArrayList<>();
        for (ModuleGroups.Group group : ModuleGroups.ALL) {
            List<Row> rows = new ArrayList<>();
            for (String id : group.ids()) {
                rows.add(new Row(id, translator.getModuleTitle(id), translator.getModuleDescription(id), enabled.test(id)));
            }
            sections.add(new Section(group, rows));
        }
        return sections;
    }

    public static int total(List<Section> sections) {
        return sections.stream().mapToInt(section -> section.rows().size()).sum();
    }

    public static long on(List<Section> sections) {
        return sections.stream().flatMap(section -> section.rows().stream()).filter(Row::on).count();
    }

    /** A module is on when it is running; worlds and the database are not registry modules: worlds follows its switch, the database is on while storage is up. */
    public static boolean running(dev.zellys.guard.ZellysGuard plugin, String id) {
        if (plugin.modules() != null && plugin.modules().get(id).isPresent()) {
            return plugin.modules().isEnabled(id);
        }
        if ("worlds".equals(id)) {
            return plugin.guardConfig() != null && plugin.guardConfig().module("worlds");
        }
        return "database".equals(id) && plugin.database() != null;
    }
}
