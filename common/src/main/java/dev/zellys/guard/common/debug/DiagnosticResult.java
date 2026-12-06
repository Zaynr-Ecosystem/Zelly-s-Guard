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
package dev.zellys.guard.common.debug;

public record DiagnosticResult(String group, String name, boolean passed, String detail) {
    public static DiagnosticResult pass(String group, String name) {
        return new DiagnosticResult(group, name, true, "");
    }
    public static DiagnosticResult fail(String group, String name, String detail) {
        return new DiagnosticResult(group, name, false, detail);
    }
}
