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
package dev.zellys.guard.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.config.EcosystemRecommended;
import dev.zellys.guard.config.EcosystemRecommended.EcosystemPlugin;
import dev.zellys.guard.config.GuardConfig;
import dev.zellys.guard.config.RecommendedService;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sun.misc.Unsafe;

class RecommendedCommandTest {

    @TempDir
    Path tempDir;

    private ZellysGuard plugin;
    private CommandSender sender;
    private List<String> messages;

    @BeforeEach
    void setup() throws Exception {
        Field unsafeField = Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        Unsafe unsafe = (Unsafe) unsafeField.get(null);
        plugin = (ZellysGuard) unsafe.allocateInstance(ZellysGuard.class);

        YamlConfiguration root = new YamlConfiguration();
        root.set("language", "en");
        root.save(tempDir.resolve("config.yml").toFile());
        for (String mod : RecommendedService.MODULE_IDS) {
            Path modDir = dev.zellys.guard.config.ModuleLayout.moduleDir(tempDir, mod);
            Files.createDirectories(modDir);
            YamlConfiguration modConf = new YamlConfiguration();
            modConf.set("enabled", false);
            modConf.save(modDir.resolve("config.yml").toFile());
        }

        Constructor<GuardConfig> ctor = GuardConfig.class.getDeclaredConstructor(
                String.class, String.class, boolean.class, boolean.class, boolean.class,
                boolean.class, boolean.class, boolean.class, boolean.class, boolean.class,
                boolean.class, Map.class, Map.class, Map.class, GuardConfig.AutoReloadSettings.class);
        ctor.setAccessible(true);
        GuardConfig config = ctor.newInstance(
                "en", "?", true, true, true, true, false, false, true, false, true,
                Map.of(), Map.of(), Map.of(), new GuardConfig.AutoReloadSettings());

        setField(plugin, "translator", new Translator(tempDir.resolve("lang"), "en", "?"));
        setField(plugin, "guardConfig", config);
        setField(org.bukkit.plugin.java.JavaPlugin.class, plugin, "dataFolder", tempDir.toFile());
        setField(org.bukkit.plugin.java.JavaPlugin.class, plugin, "logger", Logger.getLogger("GuardTest"));

        messages = new ArrayList<>();
        sender = (ConsoleCommandSender) Proxy.newProxyInstance(
                ConsoleCommandSender.class.getClassLoader(),
                new Class<?>[]{ConsoleCommandSender.class},
                (p, m, a) -> switch (m.getName()) {
                    case "hasPermission" -> true;
                    case "isOp" -> true;
                    case "sendMessage" -> {
                        if (a != null && a.length > 0 && a[0] instanceof Component c) {
                            messages.add(PlainTextComponentSerializer.plainText().serialize(c));
                        }
                        yield null;
                    }
                    default -> null;
                });
    }

    @Test
    void trioCascadeRunsAllThreeAndPreventsRecursion() {
        List<String> dispatched = new ArrayList<>();
        Set<EcosystemPlugin> trio = EnumSet.of(EcosystemPlugin.NEXUS, EcosystemPlugin.GUARD, EcosystemPlugin.BLOCKPROT_RELOADED);
        RecommendedCommand cmd = new RecommendedCommand(plugin, () -> trio, (s, c) -> {
            assertTrue(EcosystemRecommended.isExternalCascadeActive());
            dispatched.add(c);
            return true;
        }, () -> {});

        cmd.run(sender, new String[]{"all"});

        assertFalse(EcosystemRecommended.isExternalCascadeActive());
        YamlConfiguration root = YamlConfiguration.loadConfiguration(tempDir.resolve("config.yml").toFile());
        assertTrue(root.getBoolean(RecommendedService.marker("config")));
        assertEquals(List.of("zn recommended all exclude guard bpr", "bp recommended all"), dispatched);
    }

    @Test
    void excludeIsRejectedInGuardAndNeverOfferedInTabCompletion() {
        List<String> dispatched = new ArrayList<>();
        Set<EcosystemPlugin> trio = EnumSet.of(EcosystemPlugin.NEXUS, EcosystemPlugin.GUARD, EcosystemPlugin.BLOCKPROT_RELOADED);
        RecommendedCommand cmd = new RecommendedCommand(plugin, () -> trio, (s, c) -> {
            dispatched.add(c);
            return true;
        }, () -> {});

        cmd.run(sender, new String[]{"all", "exclude", "bpr"});
        cmd.run(sender, new String[]{"exclude", "nexus"});
        cmd.run(sender, new String[]{"undo", "all", "exclude", "bpr"});

        assertTrue(dispatched.isEmpty());
        assertFalse(YamlConfiguration.loadConfiguration(tempDir.resolve("config.yml").toFile())
                .getBoolean(RecommendedService.marker("config"), false));

        assertFalse(cmd.complete(sender, new String[]{""}).contains("exclude"));
        assertEquals(List.of("force"), cmd.complete(sender, new String[]{"all", ""}));
        assertTrue(cmd.complete(sender, new String[]{"undo", "all", ""}).isEmpty());
        assertTrue(cmd.complete(sender, new String[]{"all", "exclude", ""}).isEmpty());
    }

    @Test
    void externalCascadeSuppressesOutgoingGuardCascade() {
        List<String> dispatched = new ArrayList<>();
        Set<EcosystemPlugin> trio = EnumSet.of(EcosystemPlugin.NEXUS, EcosystemPlugin.GUARD, EcosystemPlugin.BLOCKPROT_RELOADED);
        RecommendedCommand cmd = new RecommendedCommand(plugin, () -> trio, (s, c) -> {
            dispatched.add(c);
            return true;
        }, () -> {});

        EcosystemRecommended.runWithinCascade(() -> cmd.run(sender, new String[]{"modules", "force"}));

        assertTrue(dispatched.isEmpty());
        assertTrue(YamlConfiguration.loadConfiguration(tempDir.resolve("modules/land/claims/config.yml").toFile()).getBoolean("enabled"));
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        setField(target.getClass(), target, name, value);
    }

    private static void setField(Class<?> cls, Object target, String name, Object value) throws Exception {
        Field f = cls.getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
