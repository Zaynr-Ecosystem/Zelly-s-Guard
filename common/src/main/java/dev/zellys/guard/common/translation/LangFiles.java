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

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

public final class LangFiles {
    public static final List<String> BUNDLED = List.of("en", "es");

    private LangFiles() {
    }

    public static List<String> sync(Path langDir, Collection<String> codes, boolean replace) {
        List<String> touched = new ArrayList<>();
        try {
            Files.createDirectories(langDir);
            for (String code : codes) {
                Path file = langDir.resolve("translations_" + code + ".yml");
                Map<String, Object> bundled = readBundledTree(code);
                if (bundled.isEmpty()) {
                    continue;
                }
                if (!Files.isRegularFile(file)) {
                    write(file, bundled);
                    touched.add(code);
                } else if (replace) {
                    Map<String, Object> disk = readTree(file);
                    Path shipped = langDir.resolve(".shipped").resolve("translations_" + code + ".yml");
                    Map<String, Object> previous = Files.isRegularFile(shipped) ? readTree(shipped) : null;
                    boolean changed = mergeMissing(disk, bundled);
                    changed |= refreshUnedited(disk, bundled, previous);
                    if (changed) {
                        write(file, disk);
                        touched.add(code);
                    }
                }
                Files.createDirectories(langDir.resolve(".shipped"));
                write(langDir.resolve(".shipped").resolve("translations_" + code + ".yml"), bundled);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return touched;
    }

    public static Map<String, String> readFlat(Path file) {
        Map<String, String> out = new HashMap<>();
        if (Files.isRegularFile(file)) {
            flatten("", readTree(file), out);
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    static void flatten(String prefix, Map<String, Object> node, Map<String, String> out) {
        for (Map.Entry<String, Object> entry : node.entrySet()) {
            String key = prefix.isEmpty() ? entry.getKey() : prefix + "." + entry.getKey();
            if (entry.getValue() instanceof Map<?, ?> child) {
                flatten(key, (Map<String, Object>) child, out);
            } else if (entry.getValue() != null) {
                out.put(key, String.valueOf(entry.getValue()));
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static boolean mergeMissing(Map<String, Object> target, Map<String, Object> source) {
        boolean changed = false;
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            Object current = target.get(entry.getKey());
            if (current == null) {
                target.put(entry.getKey(), entry.getValue());
                changed = true;
            } else if (current instanceof Map<?, ?> c && entry.getValue() instanceof Map<?, ?> s) {
                changed |= mergeMissing((Map<String, Object>) c, (Map<String, Object>) s);
            }
        }
        return changed;
    }

    @SuppressWarnings("unchecked")
    static boolean refreshUnedited(Map<String, Object> disk, Map<String, Object> bundled, Map<String, Object> previous) {
        boolean changed = false;
        for (Map.Entry<String, Object> entry : bundled.entrySet()) {
            Object current = disk.get(entry.getKey());
            Object old = previous == null ? null : previous.get(entry.getKey());
            if (current instanceof Map<?, ?> c && entry.getValue() instanceof Map<?, ?> b) {
                changed |= refreshUnedited((Map<String, Object>) c, (Map<String, Object>) b,
                        old instanceof Map<?, ?> o ? (Map<String, Object>) o : previous == null ? null : Map.of());
            } else if (current != null && !(current instanceof String) && !(current instanceof Map<?, ?>) && entry.getValue() instanceof String fresh) {
                // A YAML boolean where the shipped text is a word: older builds wrote ON and OFF unquoted, which YAML reads as true and false.
                disk.put(entry.getKey(), fresh);
                changed = true;
            } else if (current instanceof String now && entry.getValue() instanceof String fresh && !now.equals(fresh)) {
                boolean unedited = previous != null ? now.equals(old) : plain(now).equals(plain(fresh));
                if (unedited) {
                    disk.put(entry.getKey(), fresh);
                    changed = true;
                }
            }
        }
        return changed;
    }

    private static String plain(String text) {
        return java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    private static Map<String, Object> readBundledTree(String code) throws IOException {
        try (InputStream in = LangFiles.class.getResourceAsStream("/lang/translations_" + code + ".yml")) {
            if (in == null) {
                return Map.of();
            }
            Map<String, Object> raw = new Yaml().load(in);
            return raw == null ? Map.of() : raw;
        }
    }

    private static Map<String, Object> readTree(Path file) {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            Map<String, Object> raw = new Yaml().load(reader);
            return raw == null ? new LinkedHashMap<>() : new LinkedHashMap<>(raw);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void write(Path file, Map<String, Object> tree) throws IOException {
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        options.setAllowUnicode(true);
        options.setWidth(4096);
        Files.writeString(file, new Yaml(options).dump(tree), StandardCharsets.UTF_8);
    }
}