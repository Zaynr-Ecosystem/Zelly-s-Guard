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
package dev.zellys.guard.common.boot;

import java.util.List;

public final class BootReport {
    public enum State { LOADED, DISABLED, FAILED }

    public record Integration(String name, boolean found) {
    }

    public record Module(String name, State state, long millis) {
        public Module(String name, boolean enabled, long millis) {
            this(name, enabled ? State.LOADED : State.DISABLED, millis);
        }

        public boolean enabled() {
            return state == State.LOADED;
        }
    }

    private final String version;
    private final String language;
    private final List<Integration> integrations;
    private final List<Module> modules;

    public BootReport(String version, String language, List<Integration> integrations, List<Module> modules) {
        this.version = version;
        this.language = language;
        this.integrations = integrations == null ? List.of() : List.copyOf(integrations);
        this.modules = modules == null ? List.of() : List.copyOf(modules);
    }

    public String language() {
        return language;
    }

    public String version() {
        return version;
    }

    public List<Integration> integrations() {
        return integrations;
    }

    public List<Module> modules() {
        return modules;
    }
}
