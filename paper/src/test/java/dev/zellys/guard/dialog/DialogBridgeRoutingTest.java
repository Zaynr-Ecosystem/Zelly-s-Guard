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

import dev.zellys.guard.platform.BedrockIdentity;
import dev.zellys.guard.platform.BedrockPlatform;
import java.lang.reflect.Proxy;
import java.util.Optional;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertSame;

class DialogBridgeRoutingTest {
    private final RecordingDialogBridge javaBridge = new RecordingDialogBridge();
    private final RecordingDialogBridge bedrockBridge = new RecordingDialogBridge();

    @Test
    void unavailablePlatformKeepsJavaBridge() {
        BedrockPlatform platform = new FakePlatform(false, true);
        assertSame(javaBridge, DialogBridgeFactory.select(player(), javaBridge, platform, bedrockBridge, true));
    }

    @Test
    void bedrockPlayerUsesBedrockForms() {
        BedrockPlatform platform = new FakePlatform(true, true);
        assertSame(bedrockBridge, DialogBridgeFactory.select(player(), javaBridge, platform, bedrockBridge, true));
    }

    @Test
    void javaPlayerKeepsJavaBridge() {
        BedrockPlatform platform = new FakePlatform(true, false);
        assertSame(javaBridge, DialogBridgeFactory.select(player(), javaBridge, platform, bedrockBridge, true));
    }

    @Test
    void disabledBedrockFormsKeepJavaBridge() {
        BedrockPlatform platform = new FakePlatform(true, true);
        assertSame(javaBridge, DialogBridgeFactory.select(player(), javaBridge, platform, bedrockBridge, false));
    }

    @Test
    void missingCumulusBridgeKeepsJavaBridge() {
        BedrockPlatform platform = new FakePlatform(true, true);
        assertSame(javaBridge, DialogBridgeFactory.select(player(), javaBridge, platform, null, true));
    }

    @Test
    void missingPlatformKeepsJavaBridge() {
        assertSame(javaBridge, DialogBridgeFactory.select(player(), javaBridge, null, bedrockBridge, true));
    }

    @Test
    @SuppressWarnings("unchecked")
    void paperPluginYmlDeclaresOptionalFloodgateWithJoinClasspath() throws Exception {
        try (java.io.InputStream in = DialogBridgeFactory.class.getClassLoader().getResourceAsStream("paper-plugin.yml")) {
            org.junit.jupiter.api.Assertions.assertNotNull(in, "paper-plugin.yml must be present on classpath");
            String text = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            java.util.Map<String, Object> root = new org.yaml.snakeyaml.Yaml().load(text);
            java.util.Map<String, Object> dependencies = (java.util.Map<String, Object>) root.get("dependencies");
            org.junit.jupiter.api.Assertions.assertNotNull(dependencies);
            java.util.Map<String, Object> server = (java.util.Map<String, Object>) dependencies.get("server");
            org.junit.jupiter.api.Assertions.assertNotNull(server);
            java.util.Map<String, Object> floodgate = (java.util.Map<String, Object>) server.get("floodgate");
            org.junit.jupiter.api.Assertions.assertNotNull(floodgate);
            org.junit.jupiter.api.Assertions.assertEquals("BEFORE", floodgate.get("load"));
            org.junit.jupiter.api.Assertions.assertEquals(Boolean.FALSE, floodgate.get("required"));
            org.junit.jupiter.api.Assertions.assertEquals(Boolean.TRUE, floodgate.get("join-classpath"));
        }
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

    private record FakePlatform(boolean available, boolean bedrock) implements BedrockPlatform {
        @Override
        public boolean isBedrock(Player player) {
            return bedrock;
        }

        @Override
        public Optional<BedrockIdentity> identity(Player player) {
            return Optional.empty();
        }

        @Override
        public String prefix() {
            return ".";
        }
    }
}
