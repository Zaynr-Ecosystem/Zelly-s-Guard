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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;

class DialogArrangeTest {
    private static DialogButton b(String id) {
        return new DialogButton(id, Component.text(id), null, p -> {});
    }

    @Test
    void usedFirstSettingsThenDangerThenNav() {
        List<DialogButton> out = DialogChrome.arrange(List.of(
            b("nav_home"), b("delete_region"), b("module_settings"), b("list"), b("next_disabled"), b("toggle_all"), b("prev")));
        assertEquals(List.of("toggle_all", "list", "module_settings", "delete_region", "prev", "next_disabled", "nav_home"),
            out.stream().map(DialogButton::id).toList());
    }

    @Test
    void dangerDetection() {
        assertTrue(DialogChrome.isDanger("abandon"));
        assertFalse(DialogChrome.isDanger("list"));
    }
}
