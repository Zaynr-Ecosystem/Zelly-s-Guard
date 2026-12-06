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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ConfigSchemaTest {
    private final ConfigEntry dialogs = ConfigEntry.bool("config.yml", "dialogs", "core", true);
    private final ConfigEntry radius = ConfigEntry.integer("stones.yml", "types.default.radius", "stones", 10, 1, 64);
    private final ConfigEntry storage = ConfigEntry.choice("config.yml", "storage.type", "core", "sqlite", List.of("sqlite", "mysql")).restartOnly();

    @Test
    void missingListsOnlyAbsentKeys() {
        assertEquals(List.of(radius), ConfigCheck.missing(List.of(dialogs, radius), Map.of("dialogs", false)));
    }

    @Test
    void invalidValueFallsBackAndIsReported() {
        ConfigCheck.Resolved r = ConfigCheck.resolve(List.of(dialogs, radius, storage),
                Map.of("dialogs", "maybe", "types.default.radius", 500, "storage.type", "mongo"));
        assertEquals(true, r.values().get("dialogs"));
        assertEquals(10, r.values().get("types.default.radius"));
        assertEquals("sqlite", r.values().get("storage.type"));
        assertEquals(3, r.problems().size());
    }

    @Test
    void validValuesAreKept() {
        ConfigCheck.Resolved r = ConfigCheck.resolve(List.of(dialogs, radius), Map.of("dialogs", false, "types.default.radius", 12));
        assertEquals(false, r.values().get("dialogs"));
        assertEquals(12, r.values().get("types.default.radius"));
        assertTrue(r.problems().isEmpty());
    }

    @Test
    void parseConvertsEditorText() {
        assertEquals(true, ConfigCheck.parse(dialogs, "true"));
        assertEquals(20, ConfigCheck.parse(radius, "20"));
        assertThrows(IllegalArgumentException.class, () -> ConfigCheck.parse(radius, "200"));
        assertThrows(IllegalArgumentException.class, () -> ConfigCheck.parse(storage, "mongo"));
    }

    @Test
    void labelKeysAreDerivedFromPath() {
        assertEquals("config_keys.types_default_radius.label", radius.labelKey());
        assertTrue(storage.restart());
    }

    @Test
    void schemaGroupsByModuleAndFile() {
        ConfigSchema schema = new ConfigSchema();
        schema.register(dialogs);
        schema.register(radius);
        assertEquals(List.of(radius), schema.forModule("stones"));
        assertEquals(List.of(dialogs), schema.forFile("config.yml"));
        assertEquals(List.of("core", "stones"), schema.modules());
        assertThrows(IllegalStateException.class, () -> schema.register(dialogs));
    }
}
