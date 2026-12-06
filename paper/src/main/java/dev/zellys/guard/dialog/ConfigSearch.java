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
package dev.zellys.guard.dialog;

import dev.zellys.guard.common.translation.Translator;
import java.text.Normalizer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.annotations.NotNull;

/** Finds settings by key, name or explanation in both languages, and remembers each admin's last edits. */
public final class ConfigSearch {
    /** One setting: its module ({@code core} for config.yml) and its key. */
    public record Option(@NotNull String module, @NotNull String key) {
        public @NotNull String id() {
            return module + "." + key;
        }
    }

    private static final Map<UUID, Deque<Option>> RECENT = new ConcurrentHashMap<>();

    private ConfigSearch() {
    }

    /** Lower case without accents, with key punctuation read as spaces. */
    public static @NotNull String normalize(@NotNull String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT)
            .replaceAll("[\\s_\\-.:|\u203a]+", " ").trim();
    }

    /** True when every word of the query appears in the normalized text. */
    public static boolean matches(@NotNull String haystack, @NotNull String query) {
        String needle = normalize(query);
        if (needle.isEmpty()) {
            return false;
        }
        for (String word : needle.split(" ")) {
            if (!haystack.contains(word)) {
                return false;
            }
        }
        return true;
    }

    /** Everything a setting can be found by: id, module, section, name and explanation in English and Spanish. */
    public static @NotNull String haystack(@NotNull Option option) {
        StringBuilder text = new StringBuilder(option.id());
        int dot = option.key().indexOf('.');
        for (String code : List.of("en", "es")) {
            Map<String, String> words = Translator.bundled(code);
            List<String> paths = new ArrayList<>(List.of("module." + option.module() + ".title",
                    dot < 0 ? "" : "config_sections." + option.key().substring(0, dot)));
            for (String prefix : words(option.module(), option.key())) {
                paths.add(prefix + ".label");
                paths.add(prefix + ".description");
            }
            for (String path : paths) {
                text.append(' ').append(words.getOrDefault(path, ""));
            }
        }
        return normalize(GuardDialogStyles.stripColor(text.toString()));
    }

    private static final java.util.regex.Pattern NAMED = java.util.regex.Pattern.compile("(worlds|tiers)\\.([^.]+)\\.(.+)");

    /** The name of a world profile or stone tier a key belongs to, null for any other key. */
    static String owner(@NotNull String key) {
        var named = NAMED.matcher(key);
        return named.matches() ? named.group(2) : null;
    }

    /** Language paths that may describe a setting, the most precise first. */
    static @NotNull List<String> words(@NotNull String module, @NotNull String key) {
        String flat = key.replace('.', '_');
        var named = NAMED.matcher(key);
        String shared = named.matches()
            ? "config_keys." + named.group(1) + "_any_" + named.group(3).replace('.', '_') : "config_keys." + flat;
        return List.of("config_keys." + module + "__" + flat, shared);
    }

    public static @NotNull List<Option> filter(@NotNull List<Option> options, @NotNull String query) {
        List<Option> found = new ArrayList<>();
        for (Option option : options) {
            if (matches(haystack(option), query)) {
                found.add(option);
            }
        }
        return found;
    }

    public static void remember(@NotNull UUID admin, @NotNull Option option, int size) {
        Deque<Option> recent = RECENT.computeIfAbsent(admin, id -> new ArrayDeque<>());
        synchronized (recent) {
            recent.remove(option);
            recent.addFirst(option);
            while (recent.size() > Math.max(0, size)) {
                recent.removeLast();
            }
        }
    }

    public static @NotNull List<Option> recent(@NotNull UUID admin) {
        Deque<Option> recent = RECENT.get(admin);
        if (recent == null) {
            return List.of();
        }
        synchronized (recent) {
            return List.copyOf(recent);
        }
    }
}
