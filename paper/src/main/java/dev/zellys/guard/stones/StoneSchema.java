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
package dev.zellys.guard.stones;

import dev.zellys.guard.common.config.ConfigEntry;
import dev.zellys.guard.common.config.ConfigSchema;
import dev.zellys.guard.config.ConfigFiles;

public final class StoneSchema {
    public static final String FILE = ConfigFiles.moduleFile("stones");

    private StoneSchema() {
    }

    public static void register(ConfigSchema schema) {
        if (schema.find(FILE, "enabled").isEmpty()) {
            schema.register(ConfigEntry.bool(FILE, "enabled", "stones", false).restartOnly());
        }
        schema.register(ConfigEntry.bool(FILE, "require_tag", "stones", true));
        schema.register(ConfigEntry.bool(FILE, "drop_on_break", "stones", true));
        schema.register(ConfigEntry.integer(FILE, "max_per_player", "stones", 5, 1, 1000));
    }
}
