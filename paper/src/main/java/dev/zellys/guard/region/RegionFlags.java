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
package dev.zellys.guard.region;

import dev.zellys.guard.common.region.AccessRules;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class RegionFlags {
    private final Map<String, Object> flags = new ConcurrentHashMap<>();

    public void set(String flag, Object value) {
        flags.put(flag, value);
    }

    public Object get(String flag) {
        return flags.get(flag);
    }

    public boolean has(String flag) {
        return flags.containsKey(flag);
    }

    public void clear(String flag) {
        flags.remove(flag);
    }

    public boolean bool(String flag, boolean fallback) {
        return AccessRules.flag(flags.get(flag), fallback);
    }

    public Map<String, Object> all() {
        return Map.copyOf(flags);
    }
}