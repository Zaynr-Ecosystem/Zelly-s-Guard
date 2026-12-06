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

import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import java.nio.file.Path;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DialogChromeTest {
    @TempDir
    Path tempDir;

    @Test
    void breadcrumbStartsAtHomeAndJoinsEachScreen() {
        Translator t = new Translator(tempDir, "es", "?");
        DialogBodyEntry line = DialogChrome.breadcrumb(t, TranslationKey.HUB_REGIONS);
        assertEquals(t.get(TranslationKey.DIALOG_HOME) + " > " + t.get(TranslationKey.HUB_REGIONS),
            PlainTextComponentSerializer.plainText().serialize(line.text()));
        assertEquals("Inicio", t.get(TranslationKey.DIALOG_HOME));
    }
}
