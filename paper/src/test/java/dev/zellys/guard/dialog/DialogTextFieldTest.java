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
package dev.zellys.guard.dialog;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;

class DialogTextFieldTest {
    @Test
    void maxLengthGrowsToFitALongInitialValue() {
        String value = "spawn,home,homes,warp,warps,tpa,tpaccept,back";
        assertEquals(value.length(), DialogTextField.of("k", Component.text("l"), value).maxLength());
        assertEquals(32, DialogTextField.of("k", Component.text("l"), "short").maxLength());
    }
}
