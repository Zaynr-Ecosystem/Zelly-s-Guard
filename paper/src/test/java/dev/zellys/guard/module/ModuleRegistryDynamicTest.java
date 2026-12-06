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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ModuleRegistryDynamicTest {

    @Test
    void testDynamicEnableDisableAndReload() {
        AtomicBoolean enabled = new AtomicBoolean(false);
        AtomicInteger reloadCount = new AtomicInteger(0);

        GuardModule mod = new GuardModule() {
            @Override
            public String id() {
                return "testmod";
            }

            @Override
            public void enable() {
                enabled.set(true);
            }

            @Override
            public void disable() {
                enabled.set(false);
            }

            @Override
            public void reload() {
                reloadCount.incrementAndGet();
            }
        };

        ModuleRegistry registry = new ModuleRegistry(s -> {}, null);
        registry.add(mod, false);

        assertFalse(registry.isEnabled("testmod"));
        assertFalse(enabled.get());

        // Dynamically enable
        registry.syncWantedModules(Map.of("testmod", true));
        assertTrue(registry.isEnabled("testmod"));
        assertTrue(enabled.get());
        assertEquals(0, reloadCount.get());

        // Still enabled -> reloads
        registry.syncWantedModules(Map.of("testmod", true));
        assertTrue(registry.isEnabled("testmod"));
        assertEquals(1, reloadCount.get());

        // Dynamically disable
        registry.syncWantedModules(Map.of("testmod", false));
        assertFalse(registry.isEnabled("testmod"));
        assertFalse(enabled.get());
    }

    private static void assertEquals(int expected, int actual) {
        org.junit.jupiter.api.Assertions.assertEquals(expected, actual);
    }
}
