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

import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import java.nio.file.Path;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class DialogGroupingTest {
    @TempDir
    Path tempDir;

    private static DialogButton button(String id) {
        return new DialogButton(id, Component.text(id), null, p -> { });
    }

    private List<String> ids(List<DialogButton> list) {
        return DialogChrome.arrange(list).stream().map(DialogButton::id).toList();
    }

    @Test
    void groupsGetHeadersAndBulkComesFirstDangerLast() {
        Translator t = new Translator(tempDir, "en", "missing");
        List<DialogButton> out = DialogChrome.grouped(List.of(button("remove_x"), button("a"), button("give_all"), button("b"), button("tp:home"),
                button("module_settings")), t,
            DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_OVERVIEW, "a"),
            DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_USE, "b", "tp:*"));
        assertEquals(List.of("give_all", "section_dialog_section_overview", "a", "section_dialog_section_use", "b", "tp:home",
            "section_dialog_section_setup", "module_settings", "section_danger", "remove_x"), ids(out));
    }

    @Test
    void moduleSettingsJoinAnExistingSetupGroupWithoutRepeatingTheHeader() {
        Translator t = new Translator(tempDir, "en", "missing");
        List<DialogButton> out = DialogChrome.grouped(List.of(button("a"), button("create"), button("module_settings")), t,
            DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_USE, "a"),
            DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_SETUP, "create"));
        List<String> ids = ids(out);
        assertEquals(List.of("section_dialog_section_use", "a", "section_dialog_section_setup", "create", "module_settings"), ids);
    }

    @Test
    void anEmptyGroupAndAnOrphanHeaderAreDropped() {
        Translator t = new Translator(tempDir, "en", "missing");
        List<DialogButton> out = DialogChrome.grouped(List.of(button("b")), t,
            DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_OVERVIEW, "a"),
            DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_USE, "b"));
        assertEquals(List.of("section_dialog_section_use", "b"), ids(out));
        List<DialogButton> orphan = List.of(DialogChrome.section(t, TranslationKey.DIALOG_SECTION_USE), DialogChrome.section(t, TranslationKey.DIALOG_SECTION_SETUP), button("x"),
            DialogChrome.section(t, TranslationKey.DIALOG_SECTION_PEOPLE));
        assertEquals(List.of("section_dialog_section_setup", "x"), ids(orphan));
    }

    @Test
    void anUnlistedButtonJoinsTheLastGroupAndPlayerDataIsDanger() {
        Translator t = new Translator(tempDir, "en", "missing");
        List<DialogButton> out = DialogChrome.grouped(List.of(button("zzz"), button("player_data"), button("a")), t,
            DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_OVERVIEW, "a"),
            DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_USE, "b"));
        List<String> ids = ids(out);
        assertEquals(List.of("section_dialog_section_overview", "a", "section_dialog_section_use", "zzz", "section_danger", "player_data"), ids);
        assertTrue(DialogChrome.isDanger("player_data"));
        assertFalse(DialogChrome.isDanger("section_danger"));
    }
}
