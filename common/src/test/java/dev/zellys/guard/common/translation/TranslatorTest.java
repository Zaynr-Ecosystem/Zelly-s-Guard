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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TranslatorTest {
    @TempDir
    Path dir;

    @Test
    void diskOverridesBundled() throws Exception {
        Files.writeString(dir.resolve("translations_es.yml"), "prefix: \"[Prueba]\"\n");
        assertEquals("[Prueba]", new Translator(dir, "es", "?").get(TranslationKey.PREFIX));
    }

    @Test
    void missingKeyFallsBackToEnglishThenFallbackString() throws Exception {
        Files.writeString(dir.resolve("translations_xx.yml"), "other: \"x\"\n");
        Translator t = new Translator(dir, "xx", "?");
        assertEquals(Translator.bundled("en").get("prefix"), t.get(TranslationKey.PREFIX));
    }

    @Test
    void unknownLanguageUsesEnglish() {
        assertEquals("en", new Translator(dir, "zz", "?").language());
    }

    @Test
    void formatsArguments() {
        Translator t = new Translator(dir, "en", "?");
        assertEquals(String.format(Translator.bundled("en").get("boot.version"), "1.0"), t.get(TranslationKey.BOOT_VERSION, "1.0"));
    }

    @Test
    void dialogRegionAndBlacklistKeysAreLocalizedInEnglishAndSpanish() {
        Translator en = new Translator(dir, "en", "?");
        Translator es = new Translator(dir, "es", "?");

        assertTrue(en.get(TranslationKey.DIALOG_VALUE_RANGE, 1, 10).contains("1"));
        assertTrue(es.get(TranslationKey.DIALOG_VALUE_RANGE, 1, 10).contains("10"));
        assertNotEquals(en.get(TranslationKey.DIALOG_VALUE_RANGE, 1, 10), es.get(TranslationKey.DIALOG_VALUE_RANGE, 1, 10));
        assertNotEquals(en.get(TranslationKey.DIALOG_VALUE_INVALID_INT, "abc"), es.get(TranslationKey.DIALOG_VALUE_INVALID_INT, "abc"));
        assertNotEquals(en.get(TranslationKey.DIALOG_VALUE_INVALID_DECIMAL, "x"), es.get(TranslationKey.DIALOG_VALUE_INVALID_DECIMAL, "x"));
        assertNotEquals(en.get(TranslationKey.DIALOG_VALUE_VALID_OPTIONS, "a, b"), es.get(TranslationKey.DIALOG_VALUE_VALID_OPTIONS, "a, b"));
        assertNotEquals(en.get(TranslationKey.REGION_LIST_ENTRY, "spawn", 5), es.get(TranslationKey.REGION_LIST_ENTRY, "spawn", 5));
        assertNotEquals(en.get(TranslationKey.BLACKLIST_ACTIVE), es.get(TranslationKey.BLACKLIST_ACTIVE));
    }
}