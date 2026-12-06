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
package dev.zellys.guard.common.config;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

public final class ConfigSchema {
    private final List<ConfigEntry> entries = new ArrayList<>();

    public synchronized void register(ConfigEntry entry) {
        if (find(entry.file(), entry.path()).isPresent()) {
            throw new IllegalStateException(entry.file() + ":" + entry.path());
        }
        entries.add(entry);
    }

    public synchronized List<ConfigEntry> entries() {
        return List.copyOf(entries);
    }

    public synchronized List<ConfigEntry> forFile(String file) {
        return entries.stream().filter(e -> e.file().equals(file)).toList();
    }

    public synchronized List<ConfigEntry> forModule(String module) {
        return entries.stream().filter(e -> e.module().equals(module)).toList();
    }

    public synchronized Optional<ConfigEntry> find(String file, String path) {
        return entries.stream().filter(e -> e.file().equals(file) && e.path().equals(path)).findFirst();
    }

    public synchronized List<String> modules() {
        return List.copyOf(new LinkedHashSet<>(entries.stream().map(ConfigEntry::module).toList()));
    }
}