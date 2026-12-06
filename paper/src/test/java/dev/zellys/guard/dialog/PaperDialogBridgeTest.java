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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.zellys.guard.dialog.impl.PaperDialogBridge;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

class PaperDialogBridgeTest {

    @Test
    void clickOptionsUsesUnlimitedUsesForNonClosingDialogs() throws Exception {
        Field field = PaperDialogBridge.class.getDeclaredField("CLICK_OPTIONS");
        field.setAccessible(true);
        ClickCallback.Options options = (ClickCallback.Options) field.get(null);
        assertNotNull(options);
        assertEquals(
                ClickCallback.UNLIMITED_USES,
                options.uses(),
                "DialogAfterAction.NONE dialogs must use ClickCallback.UNLIMITED_USES instead of single-use callbacks"
        );
    }

    @Test
    void closeDialogInvokesPlayerCloseDialogDirectlyAndNeverCloseInventory() {
        PaperDialogBridge bridge = new PaperDialogBridge(null);

        AtomicInteger closeDialogCalls1 = new AtomicInteger();
        AtomicInteger closeInventoryCalls1 = new AtomicInteger();
        Player firstPlayer = stubPlayer(new Class<?>[]{Player.class}, closeDialogCalls1, closeInventoryCalls1);

        AtomicInteger closeDialogCalls2 = new AtomicInteger();
        AtomicInteger closeInventoryCalls2 = new AtomicInteger();
        Player secondPlayer = stubPlayer(
                new Class<?>[]{Player.class, AutoCloseable.class},
                closeDialogCalls2,
                closeInventoryCalls2
        );

        bridge.closeDialog(firstPlayer);
        bridge.closeDialog(secondPlayer);

        assertEquals(1, closeDialogCalls1.get(), "First player must receive Audience#closeDialog()");
        assertEquals(0, closeInventoryCalls1.get(), "First player must never have closeInventory() invoked");
        assertEquals(1, closeDialogCalls2.get(), "Second player type must receive Audience#closeDialog()");
        assertEquals(0, closeInventoryCalls2.get(), "Second player type must never have closeInventory() invoked");
        assertThrows(
                NoSuchMethodException.class,
                () -> PaperDialogBridge.class.getDeclaredMethod("closeDialogOrInventory", Player.class),
                "Legacy closeDialogOrInventory reflection fallback must be removed"
        );
    }

    @Test
    void selectFormWithoutActionsFallsBackToNotice() {
        assertEquals(true, PaperDialogBridge.noticeOnly(0));
        assertEquals(false, PaperDialogBridge.noticeOnly(1));
    }

    private static Player stubPlayer(Class<?>[] interfaces, AtomicInteger closeDialogCalls, AtomicInteger closeInventoryCalls) {
        return (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                interfaces,
                (proxy, method, args) -> switch (method.getName()) {
                    case "closeDialog" -> {
                        closeDialogCalls.incrementAndGet();
                        yield null;
                    }
                    case "closeInventory" -> {
                        closeInventoryCalls.incrementAndGet();
                        yield null;
                    }
                    default -> method.getReturnType() == boolean.class ? false : (method.getReturnType() == int.class ? 0 : null);
                }
        );
    }
}
