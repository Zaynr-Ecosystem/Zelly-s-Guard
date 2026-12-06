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

import java.io.InputStream;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.yaml.snakeyaml.Yaml;

public final class Translator {
    public static final String FALLBACK = "en";
    private static final Map<String, Map<String, String>> BUNDLED = new HashMap<>();

    private final String language;
    private final String fallbackString;
    private final Map<String, String> diskActive;
    private final Map<String, String> diskEnglish;

    public Translator(Path langDir, String language, String fallbackString) {
        Map<String, String> active = LangFiles.readFlat(langDir.resolve("translations_" + language + ".yml"));
        if (active.isEmpty() && bundled(language).isEmpty()) {
            language = FALLBACK;
            active = LangFiles.readFlat(langDir.resolve("translations_" + FALLBACK + ".yml"));
        }
        this.language = language;
        this.fallbackString = fallbackString;
        this.diskActive = active;
        this.diskEnglish = LangFiles.readFlat(langDir.resolve("translations_" + FALLBACK + ".yml"));
    }

    public String get(TranslationKey key) {
        if (key == null) {
            return "";
        }
        return raw(key.key());
    }

    public String get(TranslationKey key, Object... args) {
        return String.format(get(key), args == null ? new Object[]{null} : args);
    }

    public String raw(String key) {
        String text = diskActive.get(key);
        if (text == null) {
            text = bundled(language).get(key);
        }
        if (text == null) {
            text = diskEnglish.get(key);
        }
        if (text == null) {
            text = bundled(FALLBACK).get(key);
        }
        return text != null ? text : fallbackString;
    }

    public String language() {
        return language;
    }

    public int completion(String code) {
        Map<String, String> english = bundled(FALLBACK);
        Map<String, String> other = bundled(code);
        if (english.isEmpty()) {
            return 0;
        }
        long hit = english.keySet().stream().filter(other::containsKey).count();
        return (int) Math.round(hit * 100.0 / english.size());
    }

    public static synchronized Map<String, String> bundled(String code) {
        return BUNDLED.computeIfAbsent(code, Translator::loadBundled);
    }

    private static Map<String, String> loadBundled(String code) {
        try (InputStream in = Translator.class.getResourceAsStream("/lang/translations_" + code + ".yml")) {
            if (in == null) {
                return Collections.emptyMap();
            }
            Map<String, Object> raw = new Yaml().load(in);
            Map<String, String> out = new HashMap<>();
            LangFiles.flatten("", raw == null ? Map.of() : raw, out);
            return Collections.unmodifiableMap(out);
        } catch (Exception e) {
            return Collections.emptyMap();
        }
    }
    public String getModuleTitle(String moduleId) {
        String key = "module." + moduleId + ".title";
        String val = raw(key);
        if (val != null && !val.equals(fallbackString)) {
            return val;
        }
        return Character.toUpperCase(moduleId.charAt(0)) + moduleId.substring(1).replace('_', ' ');
    }

    public String getModuleDescription(String moduleId) {
        String key = "module." + moduleId + ".description";
        String val = raw(key);
        return (val != null && !val.equals(fallbackString)) ? val : "";
    }
}