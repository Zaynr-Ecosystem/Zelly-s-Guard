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
package dev.zellys.guard.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

final class PiiFilterTest {
    private static PiiFilter.Result block(String s) {
        return PiiFilter.check(s, PiiFilter.Mode.BLOCK, 7);
    }

    @Test
    void findsEmailsInPlainAndDisguisedForms() {
        for (String s : new String[] {"mail me a.b@example.com", "x_y+z@sub.example.org", "john (at) example (dot) com", "JOHN@EXAMPLE.COM"}) {
            assertTrue(block(s).found(), s);
        }
    }

    @Test
    void findsPhonesWithSeparators() {
        for (String s : new String[] {"+34 600 123 456", "600-123-456", "(555) 123-4567", "call 6001234567"}) {
            assertTrue(block(s).found(), s);
        }
    }

    @Test
    void leavesOrdinaryTextAlone() {
        for (String s : new String[] {"Welcome to my base", "Base 1234", "x 100 z 200", "Room 12 and 34", "", "my@ home", "mail: a@b"}) {
            assertFalse(block(s).found(), s);
            assertEquals(s, block(s).text());
        }
    }

    @Test
    void coordinatesWithANegativeValueAreNotAPhoneNumber() {
        assertFalse(PiiFilter.check("base at 120 64 -300", PiiFilter.Mode.BLOCK, 7).found());
        assertFalse(PiiFilter.check("x -1200 z -3400 y 64", PiiFilter.Mode.BLOCK, 7).found());
        assertTrue(PiiFilter.check("call +34 600 123 456", PiiFilter.Mode.BLOCK, 7).found());
        assertTrue(PiiFilter.check("555-123-4567", PiiFilter.Mode.BLOCK, 7).found());
    }

    @Test
    void masksOnlyThePersonalPart() {
        PiiFilter.Result r = PiiFilter.check("hi a@b.com or 600123456 ok", PiiFilter.Mode.MASK, 7);
        assertTrue(r.found());
        assertEquals("hi *** or *** ok", r.text());
    }

    @Test
    void offModeAndNullAreHarmless() {
        assertFalse(PiiFilter.check("a@b.com", PiiFilter.Mode.OFF, 7).found());
        assertFalse(PiiFilter.check(null, PiiFilter.Mode.BLOCK, 7).found());
        assertEquals(PiiFilter.Mode.BLOCK, PiiFilter.Mode.parse("nonsense"));
        assertEquals(PiiFilter.Mode.MASK, PiiFilter.Mode.parse(" Mask "));
    }
}
