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
package dev.zellys.guard.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.debug.DiagnosticResult;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.dialog.DialogBridgeFactory;
import dev.zellys.guard.dialog.DialogOrigin;
import dev.zellys.guard.dialog.LanguageMenuDialog;
import dev.zellys.guard.dialog.RecordingDialogBridge;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sun.misc.Unsafe;

public class UserInterfaceDiagnosticsTest {

    @TempDir
    Path tempDir;

    @AfterEach
    void tearDown() {
        DialogBridgeFactory.setTestBridge(null);
    }

    @Test
    void testDiagnostics() throws Exception {
        UserInterfaceDiagnostics diagnostics = new UserInterfaceDiagnostics();
        assertEquals("user_interface", diagnostics.id());
        assertThrows(NullPointerException.class, () -> diagnostics.run(null));

        Field unsafeField = Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        Unsafe unsafe = (Unsafe) unsafeField.get(null);
        ZellysGuard plugin = (ZellysGuard) unsafe.allocateInstance(ZellysGuard.class);
        Field translatorField = ZellysGuard.class.getDeclaredField("translator");
        translatorField.setAccessible(true);
        translatorField.set(plugin, new Translator(tempDir, "en", "missing"));

        RecordingDialogBridge bridge = new RecordingDialogBridge();
        DialogBridgeFactory.setTestBridge(bridge);
        Player player = (Player) Proxy.newProxyInstance(
            Player.class.getClassLoader(),
            new Class<?>[]{Player.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "getUniqueId" -> UUID.nameUUIDFromBytes("ui-diag-test".getBytes());
                case "hasPermission", "isOp", "isOnline", "isValid" -> true;
                default -> method.getReturnType().equals(boolean.class) ? false : null;
            }
        );

        Method assertScreen = UserInterfaceDiagnostics.class.getDeclaredMethod(
            "assertScreen", List.class, RecordingDialogBridge.class, String.class, Runnable.class, Runnable.class);
        assertScreen.setAccessible(true);

        List<DiagnosticResult> missingResults = new ArrayList<>();
        assertScreen.invoke(diagnostics, missingResults, bridge, "missing", (Runnable) () -> {}, (Runnable) () -> {});
        assertEquals(1, missingResults.size());
        assertFalse(missingResults.get(0).passed());
        assertEquals("screen_missing", missingResults.get(0).name());

        List<DiagnosticResult> screenResults = new ArrayList<>();
        assertScreen.invoke(
            diagnostics,
            screenResults,
            bridge,
            "lang",
            (Runnable) () -> LanguageMenuDialog.show(plugin, player, DialogOrigin.NONE),
            (Runnable) () -> LanguageMenuDialog.show(plugin, player, DialogOrigin.CONFIG)
        );
        assertEquals(5, screenResults.size());
        assertTrue(screenResults.stream().allMatch(DiagnosticResult::passed));

        // Verify Spanish ("es") translations ("Cerrar" / "Atrás") also pass
        translatorField.set(plugin, new Translator(tempDir, "es", "missing"));
        List<DiagnosticResult> esResults = new ArrayList<>();
        assertScreen.invoke(
            diagnostics,
            esResults,
            bridge,
            "lang_es",
            (Runnable) () -> LanguageMenuDialog.show(plugin, player, DialogOrigin.NONE),
            (Runnable) () -> LanguageMenuDialog.show(plugin, player, DialogOrigin.CONFIG)
        );
        assertEquals(5, esResults.size());
        assertTrue(esResults.stream().allMatch(DiagnosticResult::passed), "Spanish UI diagnostics failed: " + esResults);
    }
}
