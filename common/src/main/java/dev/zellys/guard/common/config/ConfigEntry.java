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

import java.util.List;

public record ConfigEntry(String file, String path, String module, ConfigType type, Object def, double min, double max,
        List<String> options, boolean restart, String labelKey, String descriptionKey) {

    private static ConfigEntry of(String file, String path, String module, ConfigType type, Object def, double min, double max, List<String> options) {
        String base = "config_keys." + path.replace('.', '_');
        return new ConfigEntry(file, path, module, type, def, min, max, List.copyOf(options), false, base + ".label", base + ".description");
    }

    public static ConfigEntry bool(String file, String path, String module, boolean def) {
        return of(file, path, module, ConfigType.BOOLEAN, def, 0, 0, List.of());
    }

    public static ConfigEntry integer(String file, String path, String module, int def, int min, int max) {
        return of(file, path, module, ConfigType.INT, def, min, max, List.of());
    }

    public static ConfigEntry decimal(String file, String path, String module, double def, double min, double max) {
        return of(file, path, module, ConfigType.DOUBLE, def, min, max, List.of());
    }

    public static ConfigEntry string(String file, String path, String module, String def) {
        return of(file, path, module, ConfigType.STRING, def, 0, 0, List.of());
    }

    public static ConfigEntry choice(String file, String path, String module, String def, List<String> options) {
        return of(file, path, module, ConfigType.ENUM, def, 0, 0, options);
    }

    public static ConfigEntry list(String file, String path, String module, List<String> def) {
        return of(file, path, module, ConfigType.STRING_LIST, def, 0, 0, List.of());
    }

    public ConfigEntry restartOnly() {
        return new ConfigEntry(file, path, module, type, def, min, max, options, true, labelKey, descriptionKey);
    }
}
