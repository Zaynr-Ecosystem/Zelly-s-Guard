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

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.Translator;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sun.misc.Unsafe;

final class PaginationLayoutTest {
    @TempDir
    Path tempDir;

    private ZellysGuard plugin() throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        ZellysGuard plugin = (ZellysGuard) ((Unsafe) f.get(null)).allocateInstance(ZellysGuard.class);
        Field field = ZellysGuard.class.getDeclaredField("translator");
        field.setAccessible(true);
        field.set(plugin, new Translator(tempDir, "en", "missing"));
        return plugin;
    }

    private DialogChrome.VanillaLayout layout(ZellysGuard plugin, int items, int page, int total) {
        List<DialogButton> actions = new ArrayList<>();
        for (int i = 0; i < items; i++) {
            actions.add(new DialogButton("item_" + i, Component.text(i), null, p -> { }));
        }
        actions.addAll(DialogChrome.paginationRow(plugin, page, total, p -> { }, p -> { }));
        DialogButton back = new DialogButton("back", Component.text("Back"), null, p -> { });
        return DialogChrome.vanillaLayout(actions, back, 2);
    }

    private List<String> ids(ZellysGuard plugin, int items, int page, int total) {
        return layout(plugin, items, page, total).grid().stream().map(DialogButton::id).toList();
    }

    @Test
    void pagedScreensKeepPrevExitNextInTheSameLastRow() throws Exception {
        ZellysGuard plugin = plugin();
        for (int items = 1; items <= 15; items++) {
            DialogChrome.VanillaLayout layout = layout(plugin, items, 1, 3);
            List<String> ids = ids(plugin, items, 1, 3);
            assertEquals(3, layout.columns());
            assertEquals(((items + 2) / 3) * 3 + 3, ids.size(), "only the row above the footer is completed, items=" + items);
            assertEquals(List.of("prev", "back", "next"), tail(ids), "items=" + items);
            assertEquals(null, layout.bottom());
        }
    }

    @Test
    void firstAndLastPagesGreyTheMissingDirection() throws Exception {
        ZellysGuard plugin = plugin();
        assertEquals(List.of("prev_disabled", "back", "next"), tail(ids(plugin, 4, 0, 3)));
        assertEquals(List.of("prev", "back", "next_disabled"), tail(ids(plugin, 4, 2, 3)));
    }

    @Test
    void screensWithoutPagesHaveNoGreyButtonsAndTheExitLast() throws Exception {
        ZellysGuard plugin = plugin();
        DialogChrome.VanillaLayout few = layout(plugin, 3, 0, 1);
        assertEquals(List.of("item_0", "item_1", "item_2"), ids(plugin, 3, 0, 1));
        assertEquals(1, few.columns());
        assertEquals(1, layout(plugin, 2, 0, 1).columns());
        assertEquals("back", few.bottom().id());
        assertEquals(2, layout(plugin, 4, 0, 1).columns());
        assertEquals(2, layout(plugin, 8, 0, 1).columns());
    }

    @Test
    void fullPagesEndOnACompleteRow() {
        for (int wanted = 2; wanted <= 48; wanted++) {
            for (int fixed = 0; fixed <= 5; fixed++) {
                int items = DialogChrome.perPage(wanted, fixed);
                assertEquals(0, (items + fixed) % 3);
                assertTrue(items >= wanted && items < wanted + 3);
            }
        }
    }

    @Test
    void configPagesFillEveryRowAndOnlyTheLastEndsShort() {
        List<Boolean> inForm = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            inForm.add(i % 2 == 0);
        }
        List<ConfigEditorDialog.ModulePage> pages = ConfigEditorDialog.modulePages(inForm, 12, 2);
        for (ConfigEditorDialog.ModulePage page : pages.subList(0, pages.size() - 1)) {
            assertEquals(0, (page.to() - page.from() + 2 + (page.form() ? 1 : 0)) % 3);
        }
        assertEquals(40, pages.get(pages.size() - 1).to());
    }

    private static List<String> tail(List<String> ids) {
        return ids.subList(ids.size() - 3, ids.size());
    }
}
