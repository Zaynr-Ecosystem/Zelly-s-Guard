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

import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class TranslationParityTest {
    @Test
    void referenceFilesMatchEnumExactly() {
        Set<String> keys = Arrays.stream(TranslationKey.values()).map(TranslationKey::key).collect(Collectors.toCollection(TreeSet::new));
        Set<String> en = new TreeSet<>(Translator.bundled("en").keySet());
        en.removeIf(k -> k.startsWith("config_keys.") || k.startsWith("config_sections."));
        assertEquals(keys, en);
        assertEquals(new TreeSet<>(Translator.bundled("en").keySet()), new TreeSet<>(Translator.bundled("es").keySet()));
    }

    @Test
    void everyBundledTextIsAStringNotAYamlBoolean() throws Exception {
        for (String code : new String[] {"en", "es"}) {
            try (var in = TranslationParityTest.class.getResourceAsStream("/lang/translations_" + code + ".yml")) {
                Object root = new org.yaml.snakeyaml.Yaml().load(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
                assertNoNonStrings(code, "", root);
            }
        }
    }

    private static void assertNoNonStrings(String code, String path, Object node) {
        if (node instanceof java.util.Map<?, ?> map) {
            map.forEach((k, v) -> assertNoNonStrings(code, path + "." + k, v));
        } else if (node != null && !(node instanceof String) && !(node instanceof java.util.List)) {
            org.junit.jupiter.api.Assertions.fail(code + path + " is " + node.getClass().getSimpleName() + " (" + node + "): quote it, YAML reads ON, OFF, yes and no as booleans");
        }
    }

    @Test
    void placeholdersMatchBetweenLanguages() {
        for (TranslationKey key : TranslationKey.values()) {
            String en = Translator.bundled("en").get(key.key());
            String es = Translator.bundled("es").get(key.key());
            assertEquals(en.chars().filter(c -> c == '%').count(), es.chars().filter(c -> c == '%').count(), key.key());
        }
    }
}