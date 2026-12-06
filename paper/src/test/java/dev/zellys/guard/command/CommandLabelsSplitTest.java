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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

final class CommandLabelsSplitTest {
    @Test
    void splitsOnAnyWhitespaceNotOnlySpaces() {
        assertArrayEquals(new String[] {"claim", "list"}, CommandLabels.split("claim\tlist"));
        assertArrayEquals(new String[] {"a", "b"}, CommandLabels.split("  a \u00a0 b ".replace('\u00a0', ' ')));
    }
}
