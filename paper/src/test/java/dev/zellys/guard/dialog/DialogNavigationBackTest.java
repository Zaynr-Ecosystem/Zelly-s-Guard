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
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import java.lang.reflect.Field;
import java.nio.file.Path;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sun.misc.Unsafe;

final class DialogNavigationBackTest {
    @TempDir
    Path tempDir;

    @AfterEach
    void reset() {
        DialogNavigation.externalOrigin(false);
    }

    private ZellysGuard plugin(Translator translator) throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        ZellysGuard plugin = (ZellysGuard) ((Unsafe) f.get(null)).allocateInstance(ZellysGuard.class);
        Field field = ZellysGuard.class.getDeclaredField("translator");
        field.setAccessible(true);
        field.set(plugin, translator);
        return plugin;
    }

    private String label(ZellysGuard plugin, DialogOrigin origin) {
        return PlainTextComponentSerializer.plainText().serialize(DialogNavigation.backButton(plugin, origin, p -> { }).label());
    }

    @Test
    void topLevelScreensCloseUnlessAnotherMenuOpenedThem() throws Exception {
        Translator t = new Translator(tempDir, "en", "missing");
        ZellysGuard plugin = plugin(t);
        assertEquals(t.get(TranslationKey.DIALOG_CLOSE), label(plugin, DialogOrigin.NONE));
        DialogNavigation.externalOrigin(true);
        assertEquals(t.get(TranslationKey.DIALOG_BACK), label(plugin, DialogOrigin.NONE));
    }

    @Test
    void childScreensAlwaysGoBack() throws Exception {
        Translator t = new Translator(tempDir, "en", "missing");
        ZellysGuard plugin = plugin(t);
        for (DialogOrigin origin : DialogOrigin.values()) {
            if (origin != DialogOrigin.NONE) {
                assertEquals(t.get(TranslationKey.DIALOG_BACK), label(plugin, origin), origin.name());
            }
        }
    }
}
