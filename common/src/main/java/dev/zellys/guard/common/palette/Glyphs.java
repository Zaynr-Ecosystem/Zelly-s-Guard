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

public final class Glyphs {
    private Glyphs() {}

    public static String state(boolean on, boolean colorblind) {
        if (colorblind) {
            return on ? "▲ " : "■ ";
        }
        return on ? "✔ " : "✖ ";
    }

    public static int stateColor(boolean on) {
        return on ? GuardPalette.PASTEL_MINT : GuardPalette.PASTEL_CORAL;
    }

    public static String ratio(long active, long total, boolean colorblind) {
        if (active <= 0) {
            return state(false, colorblind);
        }
        if (active >= total) {
            return state(true, colorblind);
        }
        return colorblind ? "/ " : "● ";
    }

    public static int ratioColor(long active, long total) {
        if (active <= 0) {
            return GuardPalette.PASTEL_CORAL;
        }
        return active >= total ? GuardPalette.PASTEL_MINT : GuardPalette.WARM_GOLD;
    }
}

