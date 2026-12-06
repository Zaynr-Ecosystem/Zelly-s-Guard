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
package dev.zellys.guard.module;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.common.boot.BootReport;
import dev.zellys.guard.common.translation.Translator;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModuleRegistryTest {
    @TempDir
    Path dir;

    private GuardModule module(String id, List<String> log, boolean fail) {
        return new GuardModule() {
            public String id() { return id; }
            public void enable() { if (fail) { throw new IllegalStateException(id); } log.add("on:" + id); }
            public void disable() { log.add("off:" + id); }
        };
    }

    @Test
    void failingModuleDoesNotStopOthers() {
        List<String> log = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        ModuleRegistry registry = new ModuleRegistry(warnings::add, new Translator(dir, "en", "?"));
        registry.add(module("a", log, false), true);
        registry.add(module("b", log, true), true);
        registry.add(module("c", log, false), true);
        registry.add(module("d", log, false), false);
        List<BootReport.Module> report = registry.enableAll();
        assertEquals(List.of(BootReport.State.LOADED, BootReport.State.FAILED, BootReport.State.LOADED, BootReport.State.DISABLED),
                report.stream().map(BootReport.Module::state).toList());
        assertTrue(registry.isEnabled("c"));
        assertFalse(registry.isEnabled("b"));
        assertFalse(registry.isEnabled("d"));
        assertEquals(1, warnings.size());
        registry.disableAll();
        assertEquals(List.of("on:a", "on:c", "off:c", "off:a"), log);
    }
}