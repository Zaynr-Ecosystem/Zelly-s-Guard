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
package dev.zellys.guard.platform;

import java.lang.reflect.Proxy;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BedrockPlatformTest {
    @Test
    void noopPlatformIsUnavailableAndEmpty() {
        BedrockPlatform platform = new NoopBedrockPlatform();
        Player player = player();
        assertFalse(platform.available());
        assertFalse(platform.isBedrock(player));
        assertEquals(Optional.empty(), platform.identity(player));
        assertEquals("", platform.prefix());
    }

    @Test
    void identitySeparatesGamertagFromServerName() {
        UUID id = UUID.fromString("00000000-0000-0000-0000-000000000001");
        BedrockIdentity identity = new BedrockIdentity(
            "Tim 203",
            ".Tim_203",
            id,
            "2535412345678901",
            false
        );
        assertEquals("Tim 203", identity.gamertag());
        assertEquals(".Tim_203", identity.serverName());
        assertEquals(id, identity.serverId());
        assertEquals("2535412345678901", identity.xuid());
        assertFalse(identity.linked());
        assertFalse(identity.gamertag().startsWith("."));
        assertTrue(identity.serverName().startsWith("."));
    }

    private static Player player() {
        return (Player) Proxy.newProxyInstance(
            Player.class.getClassLoader(),
            new Class<?>[]{Player.class},
            (proxy, method, arguments) -> {
                if ("toString".equals(method.getName())) {
                    return "fake-player";
                }
                if ("hashCode".equals(method.getName())) {
                    return System.identityHashCode(proxy);
                }
                if ("equals".equals(method.getName())) {
                    return proxy == arguments[0];
                }
                Class<?> type = method.getReturnType();
                if (type == boolean.class) {
                    return false;
                }
                if (type == int.class) {
                    return 0;
                }
                if (type == long.class) {
                    return 0L;
                }
                if (type == double.class) {
                    return 0.0d;
                }
                if (type == float.class) {
                    return 0.0f;
                }
                if (type == short.class) {
                    return (short) 0;
                }
                if (type == byte.class) {
                    return (byte) 0;
                }
                if (type == char.class) {
                    return (char) 0;
                }
                return null;
            });
    }
}
