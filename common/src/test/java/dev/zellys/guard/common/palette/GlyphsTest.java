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
package dev.zellys.guard.common.palette;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class GlyphsTest {
    @Test
    void stateGlyphsFollowColorblindMode() {
        assertEquals("✔ ", Glyphs.state(true, false));
        assertEquals("✖ ", Glyphs.state(false, false));
        assertEquals("▲ ", Glyphs.state(true, true));
        assertEquals("■ ", Glyphs.state(false, true));
    }

    @Test
    void ratioCoversNoneSomeAll() {
        assertEquals(GuardPalette.PASTEL_CORAL, Glyphs.ratioColor(0, 4));
        assertEquals(GuardPalette.WARM_GOLD, Glyphs.ratioColor(2, 4));
        assertEquals(GuardPalette.PASTEL_MINT, Glyphs.ratioColor(4, 4));
        assertEquals("/ ", Glyphs.ratio(2, 4, true));
        assertEquals("● ", Glyphs.ratio(2, 4, false));
        assertEquals("■ ", Glyphs.ratio(0, 0, true));
    }

    @Test
    void paletteMatchesSpec() {
        assertEquals(0xF7E08A, GuardPalette.PASTEL_YELLOW);
        assertEquals(0xE8C25A, GuardPalette.HONEY);
        assertEquals(0xFFF6CC, GuardPalette.CREAM);
        assertEquals(0xF3C27C, GuardPalette.WARM_GOLD);
    }
}

