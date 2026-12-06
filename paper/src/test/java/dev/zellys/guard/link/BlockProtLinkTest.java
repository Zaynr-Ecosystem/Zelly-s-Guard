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
package dev.zellys.guard.link;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BlockProtLinkTest {
    @org.junit.jupiter.api.BeforeEach
    void noRepeatLimit() {
        org.bukkit.configuration.MemoryConfiguration delivery = new org.bukkit.configuration.MemoryConfiguration();
        delivery.set("throttle_ms", 0);
        dev.zellys.guard.text.DeliverySettings.apply(delivery);
    }

    @org.junit.jupiter.api.AfterEach
    void defaultDelivery() {
        dev.zellys.guard.text.DeliverySettings.apply(null);
    }


    @TempDir
    Path tempDir;

    private Translator translator() {
        return new Translator(tempDir, "en", "?");
    }

    private Plugin fakePlugin(boolean enabled, Path dataFolder) {
        return (Plugin) Proxy.newProxyInstance(
                Plugin.class.getClassLoader(),
                new Class<?>[]{Plugin.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "isEnabled" -> enabled;
                    case "getDataFolder" -> dataFolder.toFile();
                    case "getName" -> "BlockProtReloaded";
                    default -> defaultValue(method.getReturnType());
                });
    }

    private PluginManager fakePluginManager(Plugin bp) {
        return (PluginManager) Proxy.newProxyInstance(
                PluginManager.class.getClassLoader(),
                new Class<?>[]{PluginManager.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("getPlugin")) {
                        String name = (String) args[0];
                        if ("BlockProtReloaded".equals(name) || "BlockProt".equals(name)) {
                            return bp;
                        }
                    }
                    return defaultValue(method.getReturnType());
                });
    }

    private Player fakePlayer(Set<String> permissions, boolean op, List<String> commands, List<String> messages) {
        return (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "hasPermission" -> permissions.contains(args[0]);
                    case "isOp" -> op;
                    case "performCommand" -> {
                        commands.add((String) args[0]);
                        yield true;
                    }
                    case "sendMessage", "sendActionBar" -> {
                        if (args[0] instanceof String text) {
                            messages.add(text);
                        } else if (args[0] != null) {
                            messages.add(args[0] instanceof net.kyori.adventure.text.Component c ? net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(c) : args[0].toString());
                        }
                        yield null;
                    }
                    default -> defaultValue(method.getReturnType());
                });
    }

    private void writeBpConfig(boolean useMenus, boolean adminTiers) throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.set("use_menus", useMenus);
        config.set("admin_tiers.enabled", adminTiers);
        config.save(tempDir.resolve("config.yml").toFile());
    }

    @Test
    void case1_installedEnabledMenusOnUserPerm() throws Exception {
        writeBpConfig(true, false);
        Plugin bp = fakePlugin(true, tempDir);
        PluginManager pm = fakePluginManager(bp);
        BlockProtLink link = new BlockProtLink(pm, translator(), () -> true);

        List<String> commands = new ArrayList<>();
        List<String> messages = new ArrayList<>();
        Player player = fakePlayer(Set.of("blockprot.user"), false, commands, messages);

        assertTrue(link.openUserMenu(player));
        assertEquals(List.of("bp user"), commands);
        assertTrue(messages.isEmpty());
    }

    @Test
    void case2_absentRecommendationTrue() {
        PluginManager pm = fakePluginManager(null);
        Translator tr = translator();
        BlockProtLink link = new BlockProtLink(pm, tr, () -> true);

        List<String> commands = new ArrayList<>();
        List<String> messages = new ArrayList<>();
        Player player = fakePlayer(Set.of("blockprot.user"), false, commands, messages);

        assertFalse(link.openUserMenu(player));
        assertTrue(commands.isEmpty());
        assertEquals(List.of(tr.get(TranslationKey.LOCK_BLOCKPROT_RECOMMENDED)), messages);
    }

    @Test
    void case3_absentRecommendationFalse() {
        PluginManager pm = fakePluginManager(null);
        Translator tr = translator();
        BlockProtLink link = new BlockProtLink(pm, tr, () -> false);

        List<String> commands = new ArrayList<>();
        List<String> messages = new ArrayList<>();
        Player player = fakePlayer(Set.of("blockprot.user"), false, commands, messages);

        assertFalse(link.openUserMenu(player));
        assertTrue(commands.isEmpty());
        assertEquals(List.of(tr.get(TranslationKey.LOCK_BLOCKPROT_MISSING)), messages);
    }

    @Test
    void case4_installedDisabled() {
        Plugin bp = fakePlugin(false, tempDir);
        PluginManager pm = fakePluginManager(bp);
        Translator tr = translator();
        BlockProtLink link = new BlockProtLink(pm, tr, () -> true);

        List<String> commands = new ArrayList<>();
        List<String> messages = new ArrayList<>();
        Player player = fakePlayer(Set.of("blockprot.user"), false, commands, messages);

        assertFalse(link.openUserMenu(player));
        assertTrue(commands.isEmpty());
        assertEquals(List.of(tr.get(TranslationKey.LOCK_BLOCKPROT_DISABLED)), messages);
    }

    @Test
    void case5_installedEnabledMenusOff() throws Exception {
        writeBpConfig(false, false);
        Plugin bp = fakePlugin(true, tempDir);
        PluginManager pm = fakePluginManager(bp);
        Translator tr = translator();
        BlockProtLink link = new BlockProtLink(pm, tr, () -> true);

        List<String> commands = new ArrayList<>();
        List<String> messages = new ArrayList<>();
        Player player = fakePlayer(Set.of("blockprot.user"), false, commands, messages);

        assertFalse(link.openUserMenu(player));
        assertTrue(commands.isEmpty());
        assertEquals(List.of(tr.get(TranslationKey.LOCK_BLOCKPROT_USE_COMMANDS)), messages);
    }

    @Test
    void case6_installedEnabledMenusOnNoPermission() throws Exception {
        writeBpConfig(true, false);
        Plugin bp = fakePlugin(true, tempDir);
        PluginManager pm = fakePluginManager(bp);
        Translator tr = translator();
        BlockProtLink link = new BlockProtLink(pm, tr, () -> true);

        List<String> commands = new ArrayList<>();
        List<String> messages = new ArrayList<>();
        Player player = fakePlayer(Set.of(), false, commands, messages);

        assertFalse(link.openUserMenu(player));
        assertTrue(commands.isEmpty());
        assertEquals(List.of(tr.get(TranslationKey.CMD_NO_PERMISSION)), messages);
    }

    @Test
    void case7_installedEnabledMenusOnAdminPerm() throws Exception {
        writeBpConfig(true, false);
        Plugin bp = fakePlugin(true, tempDir);
        PluginManager pm = fakePluginManager(bp);
        BlockProtLink link = new BlockProtLink(pm, translator(), () -> true);

        List<String> commands = new ArrayList<>();
        List<String> messages = new ArrayList<>();
        Player player = fakePlayer(Set.of("blockprot.user.admin"), false, commands, messages);

        assertTrue(link.openAdminMenu(player));
        assertEquals(List.of("bp admin"), commands);
        assertTrue(messages.isEmpty());
    }

    @Test
    void case8_installedEnabledMenusOnAdminTierPermWithTiersOn() throws Exception {
        writeBpConfig(true, true);
        Plugin bp = fakePlugin(true, tempDir);
        PluginManager pm = fakePluginManager(bp);
        BlockProtLink link = new BlockProtLink(pm, translator(), () -> true);

        List<String> commands = new ArrayList<>();
        List<String> messages = new ArrayList<>();
        Player player = fakePlayer(Set.of("blockprot.user.admin.t2"), false, commands, messages);

        assertTrue(link.openAdminMenu(player));
        assertEquals(List.of("bp admin"), commands);
        assertTrue(messages.isEmpty());
    }

    @Test
    void case9_installedEnabledMenusOnAdminTierPermWithTiersOff() throws Exception {
        writeBpConfig(true, false);
        Plugin bp = fakePlugin(true, tempDir);
        PluginManager pm = fakePluginManager(bp);
        Translator tr = translator();
        BlockProtLink link = new BlockProtLink(pm, tr, () -> true);

        List<String> commands = new ArrayList<>();
        List<String> messages = new ArrayList<>();
        Player player = fakePlayer(Set.of("blockprot.user.admin.t2"), false, commands, messages);

        assertFalse(link.openAdminMenu(player));
        assertTrue(commands.isEmpty());
        assertEquals(List.of(tr.get(TranslationKey.CMD_NO_PERMISSION)), messages);
    }

    @Test
    void case10_installedDisabledStateAndAvailability() {
        Plugin bp = fakePlugin(false, tempDir);
        PluginManager pm = fakePluginManager(bp);
        BlockProtLink link = new BlockProtLink(pm, translator(), () -> true);

        assertEquals(BlockProtLink.State.DISABLED, link.state());
        assertFalse(link.isAvailable());
        assertTrue(link.isInstalled());
    }

    @Test
    void case11_absentStateAndInstalled() {
        PluginManager pm = fakePluginManager(null);
        BlockProtLink link = new BlockProtLink(pm, translator(), () -> false);

        assertEquals(BlockProtLink.State.ABSENT, link.state());
        assertFalse(link.isInstalled());
        assertFalse(link.isAvailable());
        assertFalse(link.shouldShowEntry());
    }

    @Test
    void case12_installedEnabledMenusOffState() throws Exception {
        writeBpConfig(false, false);
        Plugin bp = fakePlugin(true, tempDir);
        PluginManager pm = fakePluginManager(bp);
        BlockProtLink link = new BlockProtLink(pm, translator(), () -> false);

        assertEquals(BlockProtLink.State.MENUS_OFF, link.state());
        assertFalse(link.isAvailable());
        assertTrue(link.isInstalled());
        assertTrue(link.shouldShowEntry());
    }

    @Test
    void case13_warnIfMenusOffLogsStartupWarningOnlyWhenMenusOff() throws Exception {
        Translator tr = translator();
        Logger logger = Logger.getLogger("BlockProtLinkTest-warnIfMenusOff");
        logger.setUseParentHandlers(false);
        List<String> warnings = new ArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                warnings.add(record.getMessage());
            }

            @Override
            public void flush() {}

            @Override
            public void close() {}
        };
        logger.addHandler(handler);
        try {
            writeBpConfig(false, false);
            BlockProtLink.warnIfMenusOff(fakePluginManager(fakePlugin(true, tempDir)), tr, logger);
            assertEquals(List.of(tr.get(TranslationKey.LOCK_BLOCKPROT_MENUS_DISABLED)), warnings);

            warnings.clear();
            writeBpConfig(true, false);
            BlockProtLink.warnIfMenusOff(fakePluginManager(fakePlugin(true, tempDir)), tr, logger);
            assertTrue(warnings.isEmpty());

            BlockProtLink.warnIfMenusOff(fakePluginManager(fakePlugin(false, tempDir)), tr, logger);
            assertTrue(warnings.isEmpty());

            BlockProtLink.warnIfMenusOff(fakePluginManager(null), tr, logger);
            assertTrue(warnings.isEmpty());
        } finally {
            logger.removeHandler(handler);
        }
    }

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive() || type == void.class) {
            return null;
        }
        if (type == boolean.class) {
            return false;
        }
        if (type == int.class) {
            return 0;
        }
        return 0L;
    }
}
