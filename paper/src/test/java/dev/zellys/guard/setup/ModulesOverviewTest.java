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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.Permissions;
import dev.zellys.guard.common.boot.ModuleGroups;
import dev.zellys.guard.common.translation.Translator;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ModulesOverviewTest {
    @TempDir
    Path dir;

    private Translator translator(String lang) throws IOException {
        for (String code : List.of("en", "es")) {
            try (InputStream in = getClass().getResourceAsStream("/lang/translations_" + code + ".yml")) {
                Files.copy(in, dir.resolve("translations_" + code + ".yml"), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        return new Translator(dir, lang, "?");
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "es"})
    void everyModuleIsListedOnceByGroupWithTitleAndPurpose(String lang) throws IOException {
        Translator t = translator(lang);
        Set<String> off = Set.of("antixray", "pvp");
        var sections = ModulesOverview.sections(t, id -> !off.contains(id));
        assertEquals(ModuleGroups.ALL.size(), sections.size());
        assertEquals(ModuleGroups.orderedIds().size(), ModulesOverview.total(sections));
        assertEquals(ModuleGroups.orderedIds().size() - 2, ModulesOverview.on(sections));
        for (var section : sections) {
            assertEquals(section.group().ids(), section.rows().stream().map(ModulesOverview.Row::id).toList());
            for (var row : section.rows()) {
                assertFalse(row.title().isBlank(), row.id());
                assertFalse(row.description().isBlank(), "purpose of " + row.id() + " in " + lang);
                assertEquals(!off.contains(row.id()), row.on());
            }
            assertFalse(t.get(section.group().title()).startsWith("boot."), "group title translated");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "es"})
    void screenAndCommandTextExistInBothLanguages(String lang) throws IOException {
        Translator t = translator(lang);
        for (String key : List.of("hub.modules", "hub.modules_tip", "modules.title", "modules.header", "modules.line",
                "modules.footer_admin", "modules.footer_player", "modules.configure", "modules.configure_tip",
                "help.usage.modules", "help.example.modules", "help.cmd.modules")) {
            String raw = t.raw(key);
            assertTrue(raw != null && !raw.isBlank() && !raw.equals("?"), key + " missing in " + lang);
        }
    }

    @org.junit.jupiter.api.Test
    void permissionExists() {
        assertEquals("zguard.modules", Permissions.MODULES.node());
    }
}
