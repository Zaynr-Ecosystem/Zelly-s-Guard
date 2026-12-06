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
package dev.zellys.guard.common.translation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LangFilesTest {
    @TempDir
    Path dir;

    @Test
    void syncWritesMissingFiles() throws Exception {
        List<String> written = LangFiles.sync(dir, List.of("en", "es"), true);
        assertEquals(List.of("en", "es"), written);
        assertTrue(Files.isRegularFile(dir.resolve("translations_es.yml")));
    }

    @Test
    void syncKeepsEditedValuesAndAddsMissing() throws Exception {
        Files.writeString(dir.resolve("translations_en.yml"), "prefix: \"[MyServer]\"\n");
        LangFiles.sync(dir, List.of("en"), true);
        var flat = LangFiles.readFlat(dir.resolve("translations_en.yml"));
        assertEquals("[MyServer]", flat.get("prefix"));
        assertEquals(TranslationKey.values().length, flat.keySet().stream()
                .filter(k -> java.util.Arrays.stream(TranslationKey.values()).anyMatch(t -> t.key().equals(k))).count());
    }

    @Test
    void syncFixesShippedTextsTheOwnerNeverEdited() throws Exception {
        Files.writeString(dir.resolve("translations_es.yml"), "prefix: \"[MiServer]\"\nhub:\n  config: Configuracion\n");
        LangFiles.sync(dir, List.of("es"), true);
        var flat = LangFiles.readFlat(dir.resolve("translations_es.yml"));
        assertEquals("[MiServer]", flat.get("prefix"));
        assertEquals(LangFiles.readFlat(dir.resolve(".shipped").resolve("translations_es.yml")).get("hub.config"), flat.get("hub.config"));
        assertTrue(flat.get("hub.config").contains("ó"));
    }

    @Test
    void syncUpdatesUneditedTextsAndKeepsEditedOnes() throws Exception {
        Files.createDirectories(dir.resolve(".shipped"));
        Files.writeString(dir.resolve(".shipped").resolve("translations_en.yml"), "prefix: \"[Old]\"\nhub:\n  config: Old wording\n");
        Files.writeString(dir.resolve("translations_en.yml"), "prefix: \"[MyServer]\"\nhub:\n  config: Old wording\n");
        LangFiles.sync(dir, List.of("en"), true);
        var flat = LangFiles.readFlat(dir.resolve("translations_en.yml"));
        assertEquals("[MyServer]", flat.get("prefix"));
        assertTrue(!"Old wording".equals(flat.get("hub.config")));
    }

    @Test
    void syncWithoutReplaceLeavesExistingFileAlone() throws Exception {
        Files.writeString(dir.resolve("translations_en.yml"), "prefix: \"[MyServer]\"\n");
        LangFiles.sync(dir, List.of("en"), false);
        assertEquals(1, LangFiles.readFlat(dir.resolve("translations_en.yml")).size());
    }

    @Test
    void aBooleanWhereTheShippedTextIsAWordIsReplaced() {
        java.util.Map<String, Object> disk = new java.util.LinkedHashMap<>(java.util.Map.of("status", new java.util.LinkedHashMap<>(java.util.Map.of("on", true))));
        java.util.Map<String, Object> bundled = java.util.Map.of("status", java.util.Map.of("on", "ON"));
        org.junit.jupiter.api.Assertions.assertTrue(LangFiles.refreshUnedited(disk, bundled, null));
        org.junit.jupiter.api.Assertions.assertEquals("ON", ((java.util.Map<?, ?>) disk.get("status")).get("on"));
    }
}