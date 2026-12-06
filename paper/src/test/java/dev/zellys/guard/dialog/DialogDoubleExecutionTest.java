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
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.dialog.impl.CumulusDialogBridge;
import dev.zellys.guard.dialog.impl.PaperDialogBridge;
import dev.zellys.guard.link.NexusLink;
import dev.zellys.guard.logging.LogCommand;
import dev.zellys.guard.logging.LogDatabase;
import dev.zellys.guard.logging.LoggingModule;
import dev.zellys.guard.platform.BedrockFormSender;
import dev.zellys.nexus.api.NexusApi;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.action.DialogActionCallback;
import io.papermc.paper.threadedregions.scheduler.AsyncScheduler;
import io.papermc.paper.threadedregions.scheduler.EntityScheduler;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.java.JavaPlugin;
import org.geysermc.cumulus.form.Form;
import org.geysermc.cumulus.form.impl.modal.ModalFormImpl;
import org.geysermc.cumulus.form.impl.simple.SimpleFormImpl;
import org.geysermc.cumulus.response.ModalFormResponse;
import org.geysermc.cumulus.response.SimpleFormResponse;
import org.geysermc.cumulus.response.impl.ModalFormResponseImpl;
import org.geysermc.cumulus.response.impl.SimpleFormResponseImpl;
import org.geysermc.cumulus.response.result.ValidFormResponseResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sun.misc.Unsafe;

final class DialogDoubleExecutionTest {
    private NexusApi previousApi;

    @AfterEach
    void restoreLink() throws Exception {
        if (previousApi != null) {
            setLinkApi(previousApi);
            previousApi = null;
        }
    }

    @Test
    void doubleClickOnDestructiveDialogActionsExecutesOnlyOncePerDialogInstance(@TempDir Path tempDir) throws Exception {
        Server server = immediateServer();
        ZellysGuard plugin = allocatePlugin(tempDir, server);
        AtomicReference<Form> sentForm = new AtomicReference<>();
        BedrockFormSender sender = new BedrockFormSender() {
            @Override
            public boolean sendForm(Player player, Form form) {
                sentForm.set(form);
                return true;
            }

            @Override
            public boolean closeForm(Player player) {
                return true;
            }
        };
        CumulusDialogBridge bridge = new CumulusDialogBridge(plugin, sender, new RecordingDialogBridge());
        Player player = fakePlayer(UUID.randomUUID(), "Admin");

        List<String> destructiveIds = List.of(
                "delete_cell",
                "delete_claim",
                "delete_region",
                "remove_lock",
                "remove_stone",
                "remove_grave",
                "rollback",
                "clear_graves",
                "reset_config",
                "toggle_all",
                "apply_recommended",
                "reload"
        );

        for (String id : destructiveIds) {
            AtomicInteger executions = new AtomicInteger();
            DialogButton button = new DialogButton(id, Component.text(id), null, p -> executions.incrementAndGet());
            bridge.showMultiAction(player, Component.text("Guard"), List.of(), List.of(button), null, 1);

            SimpleFormImpl form = (SimpleFormImpl) sentForm.get();
            assertNotNull(form);
            var click0 = ValidFormResponseResult.<SimpleFormResponse>of(SimpleFormResponseImpl.of(0, form.buttons().get(0)));
            form.callResultHandler(click0);
            form.callResultHandler(click0);

            assertEquals(1, executions.get(),
                    "Rapid double-click on destructive button '" + id + "' within same dialog instance must execute once");
        }

        AtomicInteger confirmExecutions = new AtomicInteger();
        DialogButton yes = new DialogButton("confirm", Component.text("Yes"), null, p -> confirmExecutions.incrementAndGet());
        DialogButton no = new DialogButton("cancel", Component.text("No"), null, p -> {});
        bridge.showConfirmation(player, Component.text("Confirm"), List.of(), yes, no);

        ModalFormImpl confirmForm = (ModalFormImpl) sentForm.get();
        assertNotNull(confirmForm);
        var clickYes = ValidFormResponseResult.<ModalFormResponse>of(ModalFormResponseImpl.of(0, "Yes"));
        confirmForm.callResultHandler(clickYes);
        confirmForm.callResultHandler(clickYes);
        assertEquals(1, confirmExecutions.get(), "Confirmation yes button must execute once per dialog instance");
    }

    @Test
    void nonDestructiveButtonBlocksInFlightReentryAndReleasesLockInFinally(@TempDir Path tempDir) throws Exception {
        List<Runnable> pendingOwnerTasks = new ArrayList<>();
        EntityScheduler deferringScheduler = (EntityScheduler) Proxy.newProxyInstance(
                EntityScheduler.class.getClassLoader(),
                new Class<?>[]{EntityScheduler.class},
                (proxy, method, args) -> {
                    if ("run".equals(method.getName()) && args != null && args.length >= 2) {
                        @SuppressWarnings("unchecked")
                        Consumer<Object> task = (Consumer<Object>) args[1];
                        pendingOwnerTasks.add(() -> task.accept(null));
                    }
                    return null;
                }
        );
        Server deferringServer = (Server) Proxy.newProxyInstance(
                Server.class.getClassLoader(),
                new Class<?>[]{Server.class},
                (proxy, method, args) -> "isOwnedByCurrentRegion".equals(method.getName()) ? false : defaultValue(method.getReturnType())
        );

        ZellysGuard plugin = allocatePlugin(tempDir, deferringServer);
        AtomicReference<Form> sentForm = new AtomicReference<>();
        BedrockFormSender sender = new BedrockFormSender() {
            @Override
            public boolean sendForm(Player player, Form form) {
                sentForm.set(form);
                return true;
            }

            @Override
            public boolean closeForm(Player player) {
                return true;
            }
        };
        CumulusDialogBridge bridge = new CumulusDialogBridge(plugin, sender, new RecordingDialogBridge());
        Player player = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> UUID.fromString("00000000-0000-0000-0000-000000000042");
                    case "getName" -> "Tester";
                    case "isOnline" -> true;
                    case "getScheduler" -> deferringScheduler;
                    default -> defaultValue(method.getReturnType());
                }
        );

        AtomicInteger executions = new AtomicInteger();
        DialogButton button = new DialogButton("lookup", Component.text("Lookup"), null, p -> {
            if (executions.incrementAndGet() == 1) {
                throw new IllegalStateException("simulated failure");
            }
        });
        bridge.showMultiAction(player, Component.text("Guard"), List.of(), List.of(button), null, 1);
        SimpleFormImpl form = (SimpleFormImpl) sentForm.get();
        var click0 = ValidFormResponseResult.<SimpleFormResponse>of(SimpleFormResponseImpl.of(0, form.buttons().get(0)));

        form.callResultHandler(click0);
        form.callResultHandler(click0);
        assertEquals(1, pendingOwnerTasks.size(), "Second click while first invocation is in-flight must be ignored");

        try {
            pendingOwnerTasks.remove(0).run();
        } catch (IllegalStateException expected) {
        }

        form.callResultHandler(click0);
        assertEquals(1, pendingOwnerTasks.size(), "Lock must be released in finally even after exception");
        pendingOwnerTasks.remove(0).run();
        assertEquals(2, executions.get(), "Non-destructive button must remain reusable after previous invocation completes");
    }

    @Test
    void doubleClickOnLogRollbackWhileInFlightExecutesOnceAndReleasesLockInFinally(@TempDir Path tempDir) throws Exception {
        previousApi = NexusLink.api();
        setLinkApi(null);

        List<Runnable> asyncTasks = new ArrayList<>();
        AsyncScheduler asyncScheduler = (AsyncScheduler) Proxy.newProxyInstance(
                AsyncScheduler.class.getClassLoader(),
                new Class<?>[]{AsyncScheduler.class},
                (proxy, method, args) -> {
                    if ("runNow".equals(method.getName()) && args != null && args.length >= 2) {
                        @SuppressWarnings("unchecked")
                        Consumer<Object> consumer = (Consumer<Object>) args[1];
                        asyncTasks.add(() -> consumer.accept(null));
                    }
                    return null;
                }
        );
        Server server = (Server) Proxy.newProxyInstance(
                Server.class.getClassLoader(),
                new Class<?>[]{Server.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getAsyncScheduler" -> asyncScheduler;
                    case "isOwnedByCurrentRegion", "isGlobalTickThread" -> true;
                    default -> defaultValue(method.getReturnType());
                }
        );

        ZellysGuard plugin = allocatePlugin(tempDir, server);
        LogDatabase db = new LogDatabase();
        LoggingModule module = new LoggingModule(plugin, db);
        module.setEnabled(true);
        setField(ZellysGuard.class, plugin, "loggingModule", module);

        World world = (World) Proxy.newProxyInstance(
                World.class.getClassLoader(),
                new Class<?>[]{World.class},
                (proxy, method, args) -> "getName".equals(method.getName()) ? "world" : defaultValue(method.getReturnType())
        );
        Player admin = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> UUID.fromString("00000000-0000-0000-0000-000000000099");
                    case "getName" -> "Admin";
                    case "isOnline" -> true;
                    case "getWorld" -> world;
                    case "getLocation" -> new Location(world, 0, 64, 0);
                    case "hasPermission" -> Permissions.ADMIN_T1.node().equals(args[0]);
                    default -> defaultValue(method.getReturnType());
                }
        );

        LogCommand cmd = new LogCommand(plugin);
        cmd.run(admin, new String[]{"rollback", "u:Alice"});
        cmd.run(admin, new String[]{"rollback", "u:Alice"});

        assertEquals(1, asyncTasks.size(), "Second concurrent rollback for same player must be ignored while first is in-flight");

        asyncTasks.remove(0).run();
        cmd.run(admin, new String[]{"rollback", "u:Alice"});
        assertEquals(1, asyncTasks.size(), "Rollback lock must be released in finally after completion");
        asyncTasks.remove(0).run();
        assertTrue(asyncTasks.isEmpty());
    }

    @Test
    void paperDialogBridgeCreateActionCallbackGuardsDestructiveAndInFlightClicks(@TempDir Path tempDir) throws Exception {
        Server server = immediateServer();
        ZellysGuard plugin = allocatePlugin(tempDir, server);
        PaperDialogBridge bridge = new PaperDialogBridge(plugin);
        Player player = fakePlayer(UUID.randomUUID(), "Admin");
        DialogResponseView view = (DialogResponseView) Proxy.newProxyInstance(
                DialogResponseView.class.getClassLoader(),
                new Class<?>[]{DialogResponseView.class},
                (proxy, method, args) -> defaultValue(method.getReturnType())
        );

        for (String id : List.of("delete_cell", "delete_claim", "delete_region", "remove_lock", "remove_stone", "remove_grave", "rollback", "clear_graves", "reset_config")) {
            AtomicInteger count = new AtomicInteger();
            DialogButton button = new DialogButton(id, Component.text(id), null, p -> count.incrementAndGet());
            DialogActionCallback firstDialog = bridge.createActionCallback(button, false);
            firstDialog.accept(view, player);
            firstDialog.accept(view, player);
            assertEquals(1, count.get(), "PaperDialogBridge destructive callback '" + id + "' must execute once per dialog instance");

            DialogActionCallback freshDialog = bridge.createActionCallback(button, false);
            freshDialog.accept(view, player);
            assertEquals(2, count.get(), "Fresh dialog instance must allow a new execution");
        }

        AtomicInteger confirmCount = new AtomicInteger();
        DialogButton customYes = new DialogButton("ok", Component.text("Confirm"), null, p -> confirmCount.incrementAndGet());
        DialogActionCallback forcedSingle = bridge.createActionCallback(customYes, true);
        forcedSingle.accept(view, player);
        forcedSingle.accept(view, player);
        assertEquals(1, confirmCount.get(), "Forced single-execution confirmation callback must execute once");
    }

    private static Server immediateServer() {
        return (Server) Proxy.newProxyInstance(
                Server.class.getClassLoader(),
                new Class<?>[]{Server.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "isOwnedByCurrentRegion", "isGlobalTickThread", "isPrimaryThread" -> true;
                    case "getLogger" -> Logger.getLogger("DialogDoubleExecutionTest");
                    default -> defaultValue(method.getReturnType());
                }
        );
    }

    private static Player fakePlayer(UUID id, String name) {
        return (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> id;
                    case "getName" -> name;
                    case "isOnline" -> true;
                    default -> defaultValue(method.getReturnType());
                }
        );
    }

    private static ZellysGuard allocatePlugin(Path dataDir, Server server) throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Unsafe unsafe = (Unsafe) f.get(null);
        ZellysGuard plugin = (ZellysGuard) unsafe.allocateInstance(ZellysGuard.class);

        setField(JavaPlugin.class, plugin, "server", server);
        setField(JavaPlugin.class, plugin, "dataFolder", dataDir.toFile());
        setField(JavaPlugin.class, plugin, "logger", Logger.getLogger("DialogDoubleExecutionTest"));
        setField(JavaPlugin.class, plugin, "description",
                new PluginDescriptionFile("ZellysGuard", "0.1.0", "dev.zellys.guard.ZellysGuard"));

        Translator translator = new Translator(dataDir.resolve("lang"), "en", "missing");
        setField(ZellysGuard.class, plugin, "translator", translator);
        return plugin;
    }

    private static void setField(Class<?> owner, Object target, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static void setLinkApi(NexusApi api) throws Exception {
        Method setter = NexusLink.class.getDeclaredMethod("setApiForTest", NexusApi.class);
        setter.setAccessible(true);
        setter.invoke(null, api);
    }

    private static Object defaultValue(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        if (type == double.class) return 0.0d;
        if (type == float.class) return 0.0f;
        return null;
    }
}
