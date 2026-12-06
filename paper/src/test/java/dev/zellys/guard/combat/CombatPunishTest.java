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

package dev.zellys.guard.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.config.GuardConfig;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sun.misc.Unsafe;

final class CombatPunishTest {
    @TempDir
    Path tempDir;

    private final List<String> calls = new ArrayList<>();

    private static final class Item extends ItemStack {
        @Override
        public boolean isEmpty() {
            return false;
        }
    }

    private static <T> T allocate(Class<T> type) throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        return type.cast(((Unsafe) f.get(null)).allocateInstance(type));
    }

    private static void set(Class<?> owner, Object target, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private <T> T proxy(Class<T> type, Map<String, Object> answers) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (self, method, args) -> {
            String name = method.getName();
            if (answers.containsKey(name)) {
                return answers.get(name);
            }
            if (name.startsWith("set") || name.startsWith("drop") || name.equals("spawn") || name.equals("clear")) {
                calls.add(name);
            }
            if (name.equals("dispatchCommand")) {
                calls.add("command " + args[1]);
            }
            if (name.equals("sendMessage")) {
                calls.add("message");
            }
            Class<?> returns = method.getReturnType();
            if (returns == boolean.class) {
                return false;
            }
            return returns == int.class ? 0 : null;
        }));
    }

    private List<String> quit(Map<String, Object> config, boolean dead) throws Exception {
        return quit(config, dead, PlayerQuitEvent.QuitReason.DISCONNECTED);
    }

    private List<String> quit(Map<String, Object> config, boolean dead, PlayerQuitEvent.QuitReason reason) throws Exception {
        calls.clear();
        World world = proxy(World.class, Map.of());
        PlayerInventory inventory = proxy(PlayerInventory.class,
                Map.of("getContents", new ItemStack[] {allocate(Item.class), null}));
        Player player = proxy(Player.class, Map.of("getUniqueId", UUID.randomUUID(), "getName", "Fighter",
                "getWorld", world, "getLocation", new Location(world, 0, 64, 0), "getInventory", inventory,
                "getLevel", 5, "isDead", dead));
        Player witness = proxy(Player.class, Map.of());
        Server server = proxy(Server.class, Map.of("getOnlinePlayers", List.of(witness), "isGlobalTickThread", true,
                "getConsoleSender", proxy(ConsoleCommandSender.class, Map.of())));
        GuardConfig guardConfig = allocate(GuardConfig.class);
        set(GuardConfig.class, guardConfig, "rawConfig", config);
        ZellysGuard plugin = allocate(ZellysGuard.class);
        set(ZellysGuard.class, plugin, "guardConfig", guardConfig);
        set(ZellysGuard.class, plugin, "translator", new Translator(tempDir, "en", "missing"));
        set(JavaPlugin.class, plugin, "server", server);
        set(JavaPlugin.class, plugin, "logger", Logger.getLogger("CombatPunishTest"));
        CombatManager manager = new CombatManager();
        manager.tag(player);
        new CombatListener(plugin, manager).onQuit(new PlayerQuitEvent(player, Component.empty(), reason));
        assertEquals(false, manager.isTagged(player));
        return List.copyOf(calls);
    }

    private List<String> quit(String action) throws Exception {
        return quit(Map.of("combat.punish_action", action), false);
    }

    @Test
    void warnIsTheDefaultAndOnlyAnnounces() throws Exception {
        assertEquals(List.of("message"), quit(Map.of(), false));
        assertEquals(List.of("message"), quit("warn"));
    }

    @Test
    void killOnlyKills() throws Exception {
        assertEquals(List.of("setHealth"), quit("KILL"));
    }

    @Test
    void dropInventoryKeepsTheExperience() throws Exception {
        assertEquals(List.of("dropItemNaturally", "clear"), quit("DROP_INVENTORY"));
    }

    @Test
    void dropAllAlsoDropsTheExperience() throws Exception {
        assertEquals(Arrays.asList("dropItemNaturally", "clear", "spawn", "setLevel", "setExp", "setTotalExperience"),
                quit("DROP_ALL"));
    }

    @Test
    void commandsRunFromTheConsoleWithThePlayerName() throws Exception {
        assertEquals(List.of("command jail Fighter", "command say Fighter left"), quit(Map.of("combat.punish_action", "COMMANDS",
                "combat.punish_commands", List.of("/jail <player>", "say <player> left")), false));
    }

    @Test
    void kickedPlayersAreNotPunishedButTimeoutsAre() throws Exception {
        Map<String, Object> kill = Map.of("combat.punish_action", "KILL");
        assertEquals(List.of(), quit(kill, false, PlayerQuitEvent.QuitReason.KICKED));
        assertEquals(List.of("setHealth"), quit(kill, false, PlayerQuitEvent.QuitReason.TIMED_OUT));
    }

    @Test
    void noneDisabledAndDeadPlayersAreLeftAlone() throws Exception {
        assertEquals(List.of(), quit("NONE"));
        assertEquals(List.of(), quit(Map.of("combat.punish_disconnect", false, "combat.punish_action", "KILL"), false));
        assertEquals(List.of(), quit(Map.of("combat.punish_action", "DROP_ALL"), true));
    }
}
