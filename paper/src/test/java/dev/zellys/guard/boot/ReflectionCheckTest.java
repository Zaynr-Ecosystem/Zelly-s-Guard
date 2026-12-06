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
package dev.zellys.guard.boot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.boot.ReflectionCheck.Call;
import dev.zellys.guard.boot.ReflectionCheck.Probe;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReflectionCheckTest {
    private static final ClassLoader LOADER = ReflectionCheckTest.class.getClassLoader();

    @Test
    void presentClassAndMethodsPass() {
        List<Probe> probes = List.of(new Probe("", "java.lang.String", List.of(new Call("charAt", "int"), new Call("isBlank"))));
        assertTrue(ReflectionCheck.problems(probes, LOADER, name -> true).isEmpty());
    }

    @Test
    void missingClassAndMissingMethodAreReported() {
        List<Probe> probes = List.of(
                new Probe("", "no.such.Type", List.of()),
                new Probe("", "java.lang.String", List.of(new Call("vanished", "int"))));
        List<String> problems = ReflectionCheck.problems(probes, LOADER, name -> true);
        assertEquals(2, problems.size());
        assertTrue(problems.get(0).startsWith("no.such.Type"));
        assertTrue(problems.get(1).startsWith("java.lang.String"));
    }

    @Test
    void probesOfAMissingPluginAreSkipped() {
        List<Probe> probes = List.of(new Probe("Vault", "no.such.Type", List.of()));
        assertTrue(ReflectionCheck.problems(probes, LOADER, name -> name.isEmpty()).isEmpty());
    }

    @Test
    void shippedProbesAllResolveAgainstTheCompileClasspath() {
        // Paper's own class is on the test classpath; the third-party ones are skipped as not installed.
        assertTrue(ReflectionCheck.problems(LOADER, String::isEmpty).isEmpty());
    }
}
