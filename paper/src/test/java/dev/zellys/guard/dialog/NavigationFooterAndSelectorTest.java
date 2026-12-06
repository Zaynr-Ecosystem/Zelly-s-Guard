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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class NavigationFooterAndSelectorTest {
    @TempDir
    Path tempDir;

    @Test
    void oneClaimOpensItDirectlyAndTwoOrMoreOpenTheSelector() {
        assertEquals(ClaimMenuDialog.Entry.NONE, ClaimMenuDialog.entryFor(0));
        assertEquals(ClaimMenuDialog.Entry.DIRECT, ClaimMenuDialog.entryFor(1));
        for (int claims : new int[] {2, 3, 10}) {
            assertEquals(ClaimMenuDialog.Entry.SELECT, ClaimMenuDialog.entryFor(claims), "claims=" + claims);
        }
    }

    @Test
    void selectorPagesCoverEveryClaimOnce() {
        for (int claims : new int[] {1, 2, 3, 10}) {
            List<Integer> all = new ArrayList<>();
            for (int i = 0; i < claims; i++) {
                all.add(i);
            }
            int size = 4;
            List<Integer> seen = new ArrayList<>();
            int pages = (claims + size - 1) / size;
            for (int page = 0; page < pages; page++) {
                seen.addAll(ClaimMenuDialog.pageOf(all, page, size));
            }
            assertEquals(all, seen, "claims=" + claims);
            assertEquals(ClaimMenuDialog.pageOf(all, pages - 1, size), ClaimMenuDialog.pageOf(all, 99, size));
        }
    }

    @Test
    void theExitSitsInTheFooterSlotAndHomeIsGone() {
        DialogButton exit = new DialogButton("back", Component.text("x"), null, p -> { });
        List<DialogButton> actions = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            actions.add(new DialogButton("item_" + i, Component.text(i), null, p -> { }));
        }
        DialogChrome.VanillaLayout flat = DialogChrome.vanillaLayout(actions, exit, 2);
        assertEquals("back", flat.bottom().id());
        assertTrue(flat.grid().stream().noneMatch(b -> b.id().equals(DialogChrome.HOME_ID) || b.id().equals("back")));
    }

    @Test
    void languagesComeFromTheFilesPresent() throws Exception {
        assertEquals(List.of("en", "es"), LanguageMenuDialog.availableIn(tempDir.toFile()));
        Files.writeString(tempDir.resolve("translations_fr.yml"), "x: 1\n");
        Files.writeString(tempDir.resolve("translations_pt_br.yml"), "x: 1\n");
        Files.writeString(tempDir.resolve("translations_bad name.yml"), "x: 1\n");
        assertEquals(List.of("en", "es", "fr", "pt_br"), LanguageMenuDialog.availableIn(tempDir.toFile()));
        assertEquals(List.of("en", "es"), LanguageMenuDialog.availableIn(new File(tempDir.toFile(), "missing")));
    }
}
