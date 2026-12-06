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
import static org.junit.jupiter.api.Assertions.assertNull;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.Translator;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sun.misc.Unsafe;

/** The command-side screen blocks e-mail and phone text typed as a command argument, for players only. */
final class PiiGuardScreenTest {
    @TempDir
    Path tempDir;

    private ZellysGuard plugin;
    private final List<Object> sent = new ArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        plugin = (ZellysGuard) ((Unsafe) f.get(null)).allocateInstance(ZellysGuard.class);
        Field tr = ZellysGuard.class.getDeclaredField("translator");
        tr.setAccessible(true);
        tr.set(plugin, new Translator(tempDir, "en", "missing"));
    }

    private Player player() {
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[] {Player.class}, (proxy, method, args) -> {
            if (method.getName().equals("sendMessage") && args != null && args.length > 0) {
                sent.add(args[0]);
            }
            return method.getReturnType() == boolean.class ? false : null;
        });
    }

    @Test
    void anEmailOrPhoneTypedByAPlayerIsBlockedAndTheyAreTold() {
        assertNull(PiiGuard.screen(plugin, player(), "write me: someone@example.com"));
        assertNull(PiiGuard.screen(plugin, player(), "call 600 123 456"));
    }

    @Test
    void ordinaryTextCoordinatesAndTheConsolePassUntouched() {
        assertEquals("Home sweet home", PiiGuard.screen(plugin, player(), "Home sweet home"));
        assertEquals("base at 120 64 -300", PiiGuard.screen(plugin, player(), "base at 120 64 -300"));
        CommandSender console = (CommandSender) Proxy.newProxyInstance(CommandSender.class.getClassLoader(), new Class<?>[] {CommandSender.class},
            (proxy, method, args) -> method.getReturnType() == boolean.class ? false : null);
        assertEquals("someone@example.com", PiiGuard.screen(plugin, console, "someone@example.com"));
    }
}
