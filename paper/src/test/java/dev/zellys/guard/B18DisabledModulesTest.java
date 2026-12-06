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
package dev.zellys.guard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.antixray.AntiXrayCommand;
import dev.zellys.guard.blacklist.BlacklistCommand;
import dev.zellys.guard.blacklist.BlacklistSchema;
import dev.zellys.guard.common.config.ConfigSchema;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.dialog.AntiXrayMenuDialog;
import dev.zellys.guard.dialog.BlacklistMenuDialog;
import dev.zellys.guard.dialog.DialogBridgeFactory;
import dev.zellys.guard.dialog.DialogOrigin;
import dev.zellys.guard.dialog.RecordingDialogBridge;
import dev.zellys.guard.link.NexusLink;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sun.misc.Unsafe;

final class B18DisabledModulesTest {
    @TempDir
    Path tempDir;
    private ZellysGuard plugin;
    private Translator translator;
    private RecordingDialogBridge bridge;

    @BeforeEach
    void setUp() throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Unsafe unsafe = (Unsafe) f.get(null);
        plugin = (ZellysGuard) unsafe.allocateInstance(ZellysGuard.class);
        translator = new Translator(tempDir.resolve("en"), "en", "missing");
        setField(plugin, "translator", translator);

        bridge = new RecordingDialogBridge();
        DialogBridgeFactory.setTestBridge(bridge);
        NexusLink.setApiForTest(null);
    }

    @AfterEach
    void tearDown() {
        DialogBridgeFactory.setTestBridge(null);
        NexusLink.setApiForTest(null);
        if (bridge != null) {
            bridge.clear();
        }
    }

    @Test
    void antiXrayAndBlacklistDefaultToEnabledInConfigsAndSchema() throws Exception {
        BlacklistSchema bs = new BlacklistSchema();
        assertTrue(bs.enabled);

        ConfigSchema schema = new ConfigSchema();
        BlacklistSchema.register(schema);
        assertEquals(Boolean.TRUE, schema.find(BlacklistSchema.FILE, "enabled").orElseThrow().def());

        try (InputStream axIn = getClass().getClassLoader().getResourceAsStream("modules/antixray/config.yml")) {
            assertNotNull(axIn);
            YamlConfiguration axYaml = YamlConfiguration.loadConfiguration(new InputStreamReader(axIn, StandardCharsets.UTF_8));
            assertTrue(axYaml.getBoolean("enabled", false), "modules/antixray/config.yml must have enabled: true");
        }

        try (InputStream blIn = getClass().getClassLoader().getResourceAsStream("modules/blacklist/config.yml")) {
            assertNotNull(blIn);
            YamlConfiguration blYaml = YamlConfiguration.loadConfiguration(new InputStreamReader(blIn, StandardCharsets.UTF_8));
            assertTrue(blYaml.getBoolean("enabled", false), "modules/blacklist/config.yml must have enabled: true");
        }
    }

    @Test
    void antiXrayCommandAndMenuReturnHonestUnavailableNoticeInEnglishAndSpanish() throws Exception {
        List<String> messages = new ArrayList<>();
        CommandSender console = proxySender(Set.of(Permissions.ADMIN_T1.node()), messages);
        AntiXrayCommand cmd = new AntiXrayCommand(plugin);
        String expectedEn = translator.get(TranslationKey.ANTIXRAY_UNAVAILABLE);

        cmd.run(console, new String[0]);
        cmd.run(console, new String[] {"reports"});
        cmd.run(console, new String[] {"report"});
        assertEquals(List.of(expectedEn, expectedEn, expectedEn), messages);

        Player admin = proxyPlayer(UUID.randomUUID(), Set.of(Permissions.ADMIN_T1.node()), messages);
        AntiXrayMenuDialog.show(plugin, admin, DialogOrigin.ADMIN_MENU);
        RecordingDialogBridge.Invocation inv = bridge.lastInvocation();
        assertNotNull(inv);
        assertEquals(List.<String>of(), inv.actions().stream().map(dev.zellys.guard.dialog.DialogButton::id).toList(),
                "Disabled antixray menu should offer only navigation, no fake action buttons");
        assertEquals(3, inv.entryBody().size());
        assertEquals(expectedEn, PlainTextComponentSerializer.plainText().serialize(inv.entryBody().get(2).text()));

        Translator esTranslator = new Translator(tempDir.resolve("es"), "es", "missing");
        setField(plugin, "translator", esTranslator);
        messages.clear();
        cmd.run(console, new String[] {"reports"});
        assertEquals(List.of(esTranslator.get(TranslationKey.ANTIXRAY_UNAVAILABLE)), messages);
    }

    @Test
    void blacklistCommandAndMenuReturnHonestUnavailableNoticeInEnglishAndSpanish() throws Exception {
        List<String> messages = new ArrayList<>();
        CommandSender console = proxySender(Set.of(Permissions.ADMIN_T1.node()), messages);
        BlacklistCommand cmd = new BlacklistCommand(plugin);
        String expectedEn = translator.get(TranslationKey.BLACKLIST_UNAVAILABLE);

        cmd.run(console, new String[0]);
        cmd.run(console, new String[] {"status"});
        assertEquals(List.of(expectedEn, expectedEn), messages);

        Player admin = proxyPlayer(UUID.randomUUID(), Set.of(Permissions.ADMIN_T1.node()), messages);
        BlacklistMenuDialog.show(plugin, admin, DialogOrigin.ADMIN_MENU);
        RecordingDialogBridge.Invocation inv = bridge.lastInvocation();
        assertNotNull(inv);
        assertEquals(List.<String>of(), inv.actions().stream().map(dev.zellys.guard.dialog.DialogButton::id).toList(),
                "Disabled blacklist menu should offer only navigation, no fake action buttons");
        assertEquals(3, inv.entryBody().size());
        assertEquals(expectedEn, PlainTextComponentSerializer.plainText().serialize(inv.entryBody().get(2).text()));

        Translator esTranslator = new Translator(tempDir.resolve("es"), "es", "missing");
        setField(plugin, "translator", esTranslator);
        messages.clear();
        cmd.run(console, new String[0]);
        assertEquals(List.of(esTranslator.get(TranslationKey.BLACKLIST_UNAVAILABLE)), messages);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static CommandSender proxySender(Set<String> perms, List<String> messages) {
        return (CommandSender) Proxy.newProxyInstance(
                CommandSender.class.getClassLoader(),
                new Class<?>[] {CommandSender.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "hasPermission" -> {
                            return perms.contains(String.valueOf(args[0]));
                        }
                        case "sendMessage" -> {
                            if (args != null && args.length > 0 && args[0] instanceof Component comp) {
                                messages.add(PlainTextComponentSerializer.plainText().serialize(comp));
                            }
                            return null;
                        }
                        default -> {
                            return defaultValue(method.getReturnType());
                        }
                    }
                });
    }

    private static Player proxyPlayer(UUID uuid, Set<String> perms, List<String> messages) {
        return (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[] {Player.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getUniqueId" -> {
                            return uuid;
                        }
                        case "getName" -> {
                            return "TestPlayer";
                        }
                        case "hasPermission" -> {
                            return perms.contains(String.valueOf(args[0]));
                        }
                        case "sendMessage" -> {
                            if (args != null && args.length > 0 && args[0] instanceof Component comp) {
                                messages.add(PlainTextComponentSerializer.plainText().serialize(comp));
                            }
                            return null;
                        }
                        default -> {
                            return defaultValue(method.getReturnType());
                        }
                    }
                });
    }

    private static Object defaultValue(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        if (type == double.class) return 0.0d;
        return null;
    }
}
