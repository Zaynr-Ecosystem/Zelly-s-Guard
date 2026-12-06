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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.claim.ClaimCommand;
import dev.zellys.guard.command.GuardCommand;
import dev.zellys.guard.command.LangCommand;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.config.ConfigFiles;
import dev.zellys.guard.dialog.impl.CumulusDialogBridge;
import dev.zellys.guard.graves.GraveCommand;
import dev.zellys.guard.graves.GraveManager;
import dev.zellys.guard.logging.LogCommand;
import dev.zellys.guard.logging.LogDatabase;
import dev.zellys.guard.logging.LoggingModule;
import dev.zellys.guard.logging.LoggingSchema;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionCommand;
import dev.zellys.guard.region.RegionManager;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import sun.misc.Unsafe;

final class B07GuardVerificationTest {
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
        translator = new Translator(tempDir, "en", "missing");
        Field translatorField = ZellysGuard.class.getDeclaredField("translator");
        translatorField.setAccessible(true);
        translatorField.set(plugin, translator);

        bridge = new RecordingDialogBridge();
        DialogBridgeFactory.setTestBridge(bridge);
    }

    @AfterEach
    void tearDown() {
        DialogBridgeFactory.setTestBridge(null);
        if (bridge != null) {
            bridge.clear();
        }
    }

    @Test
    void cumulusFilterDropsSpacerButtonsOnly() {
        List<DialogButton> buttons = new ArrayList<>();
        buttons.add(new DialogButton("first", Component.text("First"), Component.empty(), p -> {}));
        buttons.add(new DialogButton("spacer_1", Component.empty(), Component.empty(), p -> {}));
        buttons.add(new DialogButton("second", Component.text("Second"), Component.empty(), p -> {}));
        buttons.add(new DialogButton("spacer_3", Component.empty(), Component.empty(), p -> {}));

        List<DialogButton> filtered = CumulusDialogBridge.filterDisplayButtons(buttons);
        assertEquals(2, filtered.size());
        assertEquals("first", filtered.get(0).id());
        assertEquals("second", filtered.get(1).id());
    }

    @Test
    void dialogStylesSupportColorblindPaletteAndSymbols() {
        Component cbOn = GuardDialogStyles.indicator(true, true);
        Component cbOff = GuardDialogStyles.indicator(false, true);
        assertEquals("◆", PlainTextComponentSerializer.plainText().serialize(cbOn));
        assertEquals("◇", PlainTextComponentSerializer.plainText().serialize(cbOff));
        assertEquals(GuardDialogStyles.CB_ON, cbOn.color());
        assertEquals(GuardDialogStyles.CB_OFF, cbOff.color());

        Component stdLabel = GuardDialogStyles.toggleButtonLabel("PvP", true, false);
        Component cbLabel = GuardDialogStyles.toggleButtonLabel("PvP", false, true);
        assertEquals("✔ PvP", PlainTextComponentSerializer.plainText().serialize(stdLabel));
        assertEquals("◇ PvP", PlainTextComponentSerializer.plainText().serialize(cbLabel));
    }

    @Test
    void loggingDisabledByDefaultAndReturnsHonestUnavailableMessage() {
        assertFalse(new LoggingSchema().enabled);

        List<String> messages = new ArrayList<>();
        CommandSender console = proxySender(Set.of(Permissions.ADMIN_T1.node()), messages);
        LogCommand cmd = new LogCommand(plugin);
        String expected = translator.get(TranslationKey.LOG_UNAVAILABLE);

        cmd.run(console, new String[0]);
        cmd.run(console, new String[] {"inspect"});
        cmd.run(console, new String[] {"lookup"});
        cmd.run(console, new String[] {"rollback"});

        assertEquals(4, messages.size());
        for (String msg : messages) {
            assertEquals(expected, msg);
        }

        Player admin = proxyPlayer(UUID.randomUUID(), proxyWorld("world"), Set.of(Permissions.ADMIN_T1.node()), messages);
        LoggingMenuDialog.show(plugin, admin, DialogOrigin.ADMIN_MENU);
        RecordingDialogBridge.Invocation inv = bridge.lastInvocation();
        assertNotNull(inv);
        assertEquals(List.<String>of(), inv.actions().stream().map(DialogButton::id).toList(),
                "Disabled logging menu should offer only navigation, no fake action buttons");
    }

    @Test
    void enabledLoggingMenuDialogWiresInspectAndLookupButtons() throws Exception {
        LoggingModule loggingModule = new LoggingModule(plugin, new LogDatabase());
        loggingModule.setEnabled(true);
        Field moduleField = ZellysGuard.class.getDeclaredField("loggingModule");
        moduleField.setAccessible(true);
        moduleField.set(plugin, loggingModule);

        List<String> performedCommands = new ArrayList<>();
        World world = proxyWorld("world");
        Location loc = new Location(world, 0, 64, 0);
        UUID adminId = UUID.randomUUID();
        Player admin = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[] {Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> adminId;
                    case "getName" -> "AdminPlayer";
                    case "getWorld" -> world;
                    case "getLocation" -> loc;
                    case "hasPermission" -> Permissions.ADMIN_T1.node().equals(String.valueOf(args[0]));
                    case "performCommand" -> {
                        performedCommands.add(String.valueOf(args[0]));
                        yield true;
                    }
                    default -> defaultValue(method.getReturnType());
                });

        LoggingMenuDialog.show(plugin, admin, DialogOrigin.ADMIN_MENU);
        RecordingDialogBridge.Invocation inv = bridge.lastInvocation();
        assertNotNull(inv);
        assertEquals(List.of("inspect", "lookup", "preview", "restore", "module_settings"),
                inv.actions().stream().map(DialogButton::id).filter(id -> !DialogChrome.isSection(id)).toList());
        List<DialogButton> shown = inv.actions().stream().filter(b -> !DialogChrome.isSection(b.id())).toList();
        assertEquals("inspect", shown.get(0).id());
        assertEquals("lookup", shown.get(1).id());
        assertEquals("preview", shown.get(2).id());
        assertEquals("restore", shown.get(3).id());

        shown.get(0).onClick().handle(admin);
        shown.get(1).onClick().handle(admin);
        assertEquals(List.of("zg log inspect", "zg log lookup"), performedCommands);
    }

    @Test
    void langCommandRegisteredAndRejectsUnsupportedLanguages() {
        GuardCommand root = new GuardCommand(plugin);
        assertTrue(root.subcommands().containsKey("lang"));

        List<String> messages = new ArrayList<>();
        CommandSender admin = proxySender(Set.of(Permissions.ADMIN.node()), messages);
        LangCommand langCmd = new LangCommand(plugin);

        assertEquals(List.of("en", "es", "menu"), langCmd.complete(admin, new String[] {""}));
        langCmd.run(admin, new String[] {"fr"});
        assertEquals(List.of(translator.get(TranslationKey.LANG_INVALID, "fr")), messages);
    }

    @Test
    void graveInfoReportsSettingsAndCompletes() {
        List<String> messages = new ArrayList<>();
        Player player = proxyPlayer(UUID.randomUUID(), proxyWorld("world"), Set.of(Permissions.USER.node()), messages);
        GraveCommand cmd = new GraveCommand(plugin, new GraveManager());
        assertTrue(cmd.complete(player, new String[] {""}).contains("info"));

        cmd.run(player, new String[] {"info"});
        assertEquals(1, messages.size());
        assertTrue(messages.get(0).contains("60"));
    }

    @Test
    void regionCreateFlagAndDeleteRespectAdminT2Permission() {
        RegionManager mgr = new RegionManager();
        RegionCommand cmd = new RegionCommand(plugin, mgr, null);
        World world = proxyWorld("world");

        List<String> userMsgs = new ArrayList<>();
        Player regular = proxyPlayer(UUID.randomUUID(), world, Set.of(Permissions.USER.node()), userMsgs);
        assertFalse(cmd.complete(regular, new String[] {""}).contains("create"));
        cmd.run(regular, new String[] {"create", "spawn", "10"});
        assertNull(mgr.findByName("spawn"));
        assertEquals(List.of(translator.get(TranslationKey.CMD_NO_PERMISSION)), userMsgs);

        List<String> adminMsgs = new ArrayList<>();
        Player admin = proxyPlayer(UUID.randomUUID(), world, Set.of(Permissions.ADMIN_T2.node()), adminMsgs);
        assertTrue(cmd.complete(admin, new String[] {""}).contains("create"));

        cmd.run(admin, new String[] {"create", "spawn", "10"});
        Region created = mgr.findByName("spawn");
        assertNotNull(created);

        cmd.run(admin, new String[] {"flag", "spawn", "pvp", "deny"});
        assertTrue(created.flags().has("pvp"));
        assertFalse(created.flags().bool("pvp", true));

        cmd.run(admin, new String[] {"flag", "spawn", "pvp", "none"});
        assertFalse(created.flags().has("pvp"));

        cmd.run(admin, new String[] {"delete", "spawn"});
        assertNull(mgr.findByName("spawn"));
    }

    @Test
    void claimCommandCreatesAndUpdatesClaimFlags() {
        RegionManager mgr = new RegionManager();
        ClaimCommand cmd = new ClaimCommand(plugin, mgr, null);
        World world = proxyWorld("world");
        List<String> msgs = new ArrayList<>();
        Player player = proxyPlayer(UUID.randomUUID(), world, Set.of(Permissions.USER.node()), msgs);

        assertTrue(cmd.complete(player, new String[] {""}).containsAll(List.of("wand", "create", "flag")));
        org.bukkit.Location c1 = new org.bukkit.Location(world, -6, 64, -6);
        org.bukkit.Location c2 = new org.bukkit.Location(world, 6, 64, 6);
        assertTrue(dev.zellys.guard.claim.ClaimTool.createClaimFromCorners(plugin, mgr, null, player, c1, c2, false));
        assertEquals(0, mgr.all().size());
        assertTrue(dev.zellys.guard.claim.ClaimTool.createClaimFromCorners(plugin, mgr, null, player, c1, c2, true));
        assertEquals(1, mgr.all().size());

        cmd.run(player, new String[] {"flag", "build", "allow"});
        Region claim = mgr.all().iterator().next();
        assertTrue(claim.flags().bool("build", false));
    }

    @Test
    void prankInventoryClassesAreRemovedAndPrankDialogUsesLevels() {
        assertThrows(ClassNotFoundException.class, () -> Class.forName("dev.zellys.guard.dialog.PrankInventoryHolder"));
        assertThrows(ClassNotFoundException.class, () -> Class.forName("dev.zellys.guard.dialog.PrankInventoryListener"));

        Player admin = proxyPlayer(UUID.randomUUID(), proxyWorld("world"), Set.of(Permissions.ADMIN_T1.node()), new ArrayList<>());
        PrankDialog.show(plugin, admin, DialogOrigin.USER_MENU);
        RecordingDialogBridge.Invocation inv = bridge.lastInvocation();
        assertNotNull(inv);
        List<String> ids = inv.actions().stream().map(DialogButton::id).filter(id -> !id.startsWith("spacer_")).toList();
        assertEquals(List.of("level_1", "level_2", "level_3", "level_4", "level_5", "level_5_5", "level_6"), ids);
    }

    @Test
    void configEditorActionButtonsHaveNoCheckmarksAndNoSpacerButtons() throws Exception {
        Field dataFolderField = JavaPlugin.class.getDeclaredField("dataFolder");
        dataFolderField.setAccessible(true);
        dataFolderField.set(plugin, tempDir.toFile());
        Field classLoaderField = JavaPlugin.class.getDeclaredField("classLoader");
        classLoaderField.setAccessible(true);
        classLoaderField.set(plugin, ZellysGuard.class.getClassLoader());
        Field loggerField = JavaPlugin.class.getDeclaredField("logger");
        loggerField.setAccessible(true);
        loggerField.set(plugin, java.util.logging.Logger.getLogger("B07GuardTest"));

        for (String mod : ConfigFiles.MODULES) {
            Path modPath = tempDir.resolve(ConfigFiles.moduleFile(mod));
            Files.createDirectories(modPath.getParent());
            YamlConfiguration modCfg = new YamlConfiguration();
            modCfg.set("enabled", true);
            if ("pvp".equals(mod)) {
                modCfg.set("combat-tag.enabled", true);
            }
            modCfg.save(modPath.toFile());
        }

        Player admin = proxyPlayer(UUID.randomUUID(), proxyWorld("world"), Set.of(Permissions.ADMIN.node()), new ArrayList<>());

        bridge.clear();
        ConfigEditorDialog.show(plugin, admin, DialogOrigin.ADMIN_MENU);
        RecordingDialogBridge.Invocation rootInv = bridge.lastInvocation();
        assertNotNull(rootInv);
        assertFalse(rootInv.actions().stream().anyMatch(b -> b.id().startsWith("spacer_")),
                "Guard ConfigEditorDialog root must not emit spacer filler buttons");

        DialogButton toggleAll = rootInv.actions().stream()
                .filter(b -> "toggle_all".equals(b.id()))
                .findFirst()
                .orElseThrow();
        String toggleAllLabel = PlainTextComponentSerializer.plainText().serialize(toggleAll.label());
        assertFalse(toggleAllLabel.contains("✔") || toggleAllLabel.contains("✖")
                || toggleAllLabel.contains("◆") || toggleAllLabel.contains("◇")
                || toggleAllLabel.contains("[V]") || toggleAllLabel.contains("[X]"),
                "Action button toggle_all must not carry state markers: " + toggleAllLabel);

        DialogButton modStones = rootInv.actions().stream()
                .filter(b -> "mod_stones".equals(b.id()))
                .findFirst()
                .orElseThrow();
        String modStonesLabel = PlainTextComponentSerializer.plainText().serialize(modStones.label());
        assertTrue(modStonesLabel.startsWith("✔ "), "Boolean module state must keep checkmark: " + modStonesLabel);

        bridge.clear();
        ConfigEditorDialog.showModule(plugin, admin, "core", DialogOrigin.ADMIN_MENU);
        RecordingDialogBridge.Invocation coreInv = bridge.lastInvocation();
        assertNotNull(coreInv);
        assertFalse(coreInv.actions().stream().anyMatch(b -> b.id().startsWith("spacer_")),
                "Guard ConfigEditorDialog core view must not emit spacer filler buttons");

        bridge.clear();
        ConfigEditorDialog.showModule(plugin, admin, "pvp", DialogOrigin.ADMIN_MENU);
        RecordingDialogBridge.Invocation pvpInv = bridge.lastInvocation();
        assertNotNull(pvpInv);
        assertFalse(pvpInv.actions().stream().anyMatch(b -> b.id().startsWith("spacer_")),
                "Guard ConfigEditorDialog module view must not emit spacer filler buttons");

        DialogButton toggleBools = pvpInv.actions().stream()
                .filter(b -> "toggle_module_bools".equals(b.id()))
                .findFirst()
                .orElseThrow();
        String toggleBoolsLabel = PlainTextComponentSerializer.plainText().serialize(toggleBools.label());
        assertFalse(toggleBoolsLabel.contains("✔") || toggleBoolsLabel.contains("✖")
                || toggleBoolsLabel.contains("◆") || toggleBoolsLabel.contains("◇")
                || toggleBoolsLabel.contains("[V]") || toggleBoolsLabel.contains("[X]"),
                "Action button toggle_module_bools must not carry state markers: " + toggleBoolsLabel);
    }

    @Test
    void configEditorUsesDialogNavigationAndHandlesNullOrigin() throws Exception {
        Field dataFolderField = JavaPlugin.class.getDeclaredField("dataFolder");
        dataFolderField.setAccessible(true);
        dataFolderField.set(plugin, tempDir.toFile());
        Field classLoaderField = JavaPlugin.class.getDeclaredField("classLoader");
        classLoaderField.setAccessible(true);
        classLoaderField.set(plugin, ZellysGuard.class.getClassLoader());
        Field loggerField = JavaPlugin.class.getDeclaredField("logger");
        loggerField.setAccessible(true);
        loggerField.set(plugin, java.util.logging.Logger.getLogger("B07GuardTest"));

        Player admin = proxyPlayer(UUID.randomUUID(), proxyWorld("world"), Set.of(Permissions.ADMIN.node()), new ArrayList<>());
        String closeLabel = GuardDialogStyles.stripColor(translator.get(TranslationKey.DIALOG_CLOSE));
        String backLabel = GuardDialogStyles.stripColor(translator.get(TranslationKey.DIALOG_BACK));
        String rootTitle = GuardDialogStyles.stripColor(translator.get(TranslationKey.HUB_CONFIG));

        bridge.clear();
        ConfigEditorDialog.show(plugin, admin, null);
        RecordingDialogBridge.Invocation nullRootInv = bridge.lastInvocation();
        assertNotNull(nullRootInv);
        assertNotNull(nullRootInv.exitButton());
        assertEquals("back", nullRootInv.exitButton().id());
        assertEquals(closeLabel, PlainTextComponentSerializer.plainText().serialize(nullRootInv.exitButton().label()));
        assertFalse(nullRootInv.actions().stream().anyMatch(b -> b.id().startsWith("spacer_")));
        for (DialogButton action : nullRootInv.actions()) {
            if ("toggle_all".equals(action.id()) || "apply_recommended".equals(action.id())) {
                String label = PlainTextComponentSerializer.plainText().serialize(action.label());
                assertFalse(label.contains("✔") || label.contains("✖") || label.contains("◆") || label.contains("◇"));
            }
        }
        nullRootInv.exitButton().onClick().handle(admin);
        assertTrue(bridge.wasClosed());

        for (DialogOrigin origin : new DialogOrigin[] {null, DialogOrigin.NONE}) {
            bridge.clear();
            ConfigEditorDialog.showModule(plugin, admin, "core", origin);
            RecordingDialogBridge.Invocation modInv = bridge.lastInvocation();
            assertNotNull(modInv);
            assertFalse(modInv.actions().stream().anyMatch(b -> b.id().startsWith("spacer_")));
            for (DialogButton action : modInv.actions()) {
                if ("apply_recommended_core".equals(action.id())) {
                    String label = PlainTextComponentSerializer.plainText().serialize(action.label());
                    assertFalse(label.contains("✔") || label.contains("✖") || label.contains("◆") || label.contains("◇"));
                }
            }
            assertNotNull(modInv.exitButton());
            assertEquals("back", modInv.exitButton().id());
            assertEquals(backLabel, PlainTextComponentSerializer.plainText().serialize(modInv.exitButton().label()));

            modInv.exitButton().onClick().handle(admin);
            RecordingDialogBridge.Invocation backInv = bridge.lastInvocation();
            assertNotNull(backInv);
            assertTrue(PlainTextComponentSerializer.plainText().serialize(backInv.title()).startsWith(rootTitle));
            assertEquals(closeLabel, PlainTextComponentSerializer.plainText().serialize(backInv.exitButton().label()));
        }

        bridge.clear();
        ConfigValueDialog.openText(plugin, admin, "test.key", "Test Key", "val", s -> null, s -> {}, () -> {});
        RecordingDialogBridge.Invocation valueInv = bridge.lastInvocation();
        assertNotNull(valueInv);
        assertNotNull(valueInv.exitButton());
        assertEquals("back", valueInv.exitButton().id());
        assertEquals(backLabel, PlainTextComponentSerializer.plainText().serialize(valueInv.exitButton().label()));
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
                        case "sendMessage", "sendActionBar" -> {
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

    private static Player proxyPlayer(UUID uuid, World world, Set<String> perms, List<String> messages) {
        Location loc = new Location(world, 0, 64, 0);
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
                        case "getWorld" -> {
                            return world;
                        }
                        case "getLocation" -> {
                            return loc;
                        }
                        case "hasPermission" -> {
                            return perms.contains(String.valueOf(args[0]));
                        }
                        case "sendMessage", "sendActionBar" -> {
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

    private static World proxyWorld(String name) {
        return (World) Proxy.newProxyInstance(
                World.class.getClassLoader(),
                new Class<?>[] {World.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getName" -> name;
                    case "getMinHeight" -> -64;
                    case "getMaxHeight" -> 320;
                    case "equals" -> proxy == args[0];
                    default -> defaultValue(method.getReturnType());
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
