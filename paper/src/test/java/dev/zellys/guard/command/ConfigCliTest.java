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
package dev.zellys.guard.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.common.config.ConfigEntry;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.config.ConfigFiles;
import java.util.List;
import org.junit.jupiter.api.Test;

class ConfigCliTest {

    @Test
    void consoleControlLimitsWhatTheConsoleMayDo() {
        for (String verb : ConfigCli.VERBS) {
            assertTrue(ConfigCli.allowed("full", verb));
            assertTrue(ConfigCli.allowed(null, verb));
            assertFalse(ConfigCli.allowed("off", verb));
            assertEquals(!verb.equals("set"), ConfigCli.allowed("toggles", verb));
        }
    }

    @Test
    void valuesKeepTheKindAndTheLimitsOfTheSetting() {
        assertEquals(true, ConfigCli.parse(false, "on"));
        assertNull(ConfigCli.parse(false, "maybe"));
        assertNull(ConfigCli.parse(3, "three"));
        assertEquals(List.of("tp", "home"), ConfigCli.parse(List.of(), "tp, home"));
        ConfigEntry number = ConfigEntry.integer("f", "k", "combat", 15, 1, 300);
        assertTrue(ConfigCli.fits(number, 20));
        assertFalse(ConfigCli.fits(number, 0));
        ConfigEntry choice = ConfigEntry.choice("f", "k", "core", "full", List.of("full", "off"));
        assertTrue(ConfigCli.fits(choice, "off"));
        assertFalse(ConfigCli.fits(choice, "half"));
    }

    @Test
    void everyModuleExplainsItselfInBothLanguages() {
        for (String code : List.of("en", "es")) {
            var words = Translator.bundled(code);
            for (String module : ConfigFiles.MODULES) {
                for (String part : List.of("description", "what", "usage", "example")) {
                    String text = words.get("module." + module + "." + part);
                    assertTrue(text != null && !text.isBlank(), code + " " + module + "." + part);
                }
                assertTrue(words.get("module." + module + ".example").startsWith("/zg "), code + " " + module);
            }
        }
    }
}
