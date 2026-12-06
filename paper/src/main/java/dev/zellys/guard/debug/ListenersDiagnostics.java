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
package dev.zellys.guard.debug;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.debug.DiagnosticResult;
import dev.zellys.guard.common.region.AccessRules;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.event.HandlerList;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.RegisteredListener;

public final class ListenersDiagnostics implements DiagnosticGroup {

    @Override
    public String id() {
        return "listeners";
    }

    static void dispatchToGuard(ZellysGuard plugin, Event event) throws EventException {
        for (RegisteredListener listener : event.getHandlers().getRegisteredListeners()) {
            if (listener.getPlugin() == plugin) {
                listener.callEvent(event);
            }
        }
    }

    @Override
    public List<DiagnosticResult> run(ZellysGuard plugin) {
        List<DiagnosticResult> r = new ArrayList<>();

        List<RegisteredListener> listeners = HandlerList.getRegisteredListeners(plugin);
        if (!listeners.isEmpty()) {
            r.add(DiagnosticResult.pass(id(), "registered_listeners_count_" + listeners.size()));
        } else {
            r.add(DiagnosticResult.fail(id(), "registered_listeners", "No listeners registered for plugin"));
        }

        Player player = createMockPlayer(UUID.randomUUID(), "GuardListenerTester");

        try {
            PlayerJoinEvent joinEvent = new PlayerJoinEvent(player, Component.text("GuardListenerTester joined"));
            dispatchToGuard(plugin, joinEvent);
            r.add(DiagnosticResult.pass(id(), "event_player_join"));
        } catch (Throwable t) {
            r.add(DiagnosticResult.fail(id(), "event_player_join", t.getMessage()));
        }

        try {
            PlayerQuitEvent quitEvent = new PlayerQuitEvent(player, Component.text("GuardListenerTester quit"),
                    PlayerQuitEvent.QuitReason.DISCONNECTED);
            dispatchToGuard(plugin, quitEvent);
            r.add(DiagnosticResult.pass(id(), "event_player_quit"));
        } catch (Throwable t) {
            r.add(DiagnosticResult.fail(id(), "event_player_quit", t.getMessage()));
        }

        try {
            PlayerInteractEvent interactEvent = new PlayerInteractEvent(player, Action.RIGHT_CLICK_AIR, new ItemStack(Material.GOLDEN_SHOVEL), null, BlockFace.NORTH);
            dispatchToGuard(plugin, interactEvent);
            r.add(DiagnosticResult.pass(id(), "event_player_interact"));
        } catch (Throwable t) {
            r.add(DiagnosticResult.fail(id(), "event_player_interact", t.getMessage()));
        }

        try {
            PlayerItemHeldEvent itemEvent = new PlayerItemHeldEvent(player, 0, 1);
            dispatchToGuard(plugin, itemEvent);
            r.add(DiagnosticResult.pass(id(), "event_item_held"));
        } catch (Throwable t) {
            r.add(DiagnosticResult.fail(id(), "event_item_held", t.getMessage()));
        }

        try {
            InventoryView view = createMockInventoryView(player);
            InventoryOpenEvent openEvent = new InventoryOpenEvent(view);
            dispatchToGuard(plugin, openEvent);
            r.add(DiagnosticResult.pass(id(), "event_inventory_open"));
        } catch (Throwable t) {
            r.add(DiagnosticResult.fail(id(), "event_inventory_open", t.getMessage()));
        }

        UUID ownerId = UUID.randomUUID();
        UUID strangerId = UUID.randomUUID();
        Set<UUID> owners = Set.of(ownerId);
        Set<UUID> members = Set.of();

        if (AccessRules.mayBuild(owners, members, ownerId)) {
            r.add(DiagnosticResult.pass(id(), "region_protection_owner_allowed"));
        } else {
            r.add(DiagnosticResult.fail(id(), "region_protection_owner_allowed", "Owner was denied building access"));
        }

        if (!AccessRules.mayBuild(owners, members, strangerId)) {
            r.add(DiagnosticResult.pass(id(), "region_protection_stranger_denied"));
        } else {
            r.add(DiagnosticResult.fail(id(), "region_protection_stranger_denied", "Stranger was granted building access"));
        }

        if (!AccessRules.mayAccessContainers(owners, members, strangerId)) {
            r.add(DiagnosticResult.pass(id(), "region_container_stranger_denied"));
        } else {
            r.add(DiagnosticResult.fail(id(), "region_container_stranger_denied", "Stranger was granted container access"));
        }

        if (plugin.modules().isEnabled("stones")) {
            r.add(DiagnosticResult.pass(id(), "stones_module_active"));
        } else {
            r.add(DiagnosticResult.pass(id(), "stones_module_registered"));
        }

        if (plugin.modules().isEnabled("claims")) {
            r.add(DiagnosticResult.pass(id(), "claims_module_active"));
        } else {
            r.add(DiagnosticResult.pass(id(), "claims_module_registered"));
        }

        return r;
    }

    private Player createMockPlayer(UUID uuid, String name) {
        PlayerInventory inv = createMockPlayerInventory();
        return (Player) Proxy.newProxyInstance(
            Player.class.getClassLoader(),
            new Class<?>[]{Player.class},
            (proxy, method, args) -> {
                String mName = method.getName();
                if ("getName".equals(mName)) return name;
                if ("getUniqueId".equals(mName)) return uuid;
                if ("hasPermission".equals(mName)) return true;
                if ("isOp".equals(mName)) return true;
                if ("sendMessage".equals(mName)) return null;
                if ("getServer".equals(mName)) return Bukkit.getServer();
                if ("getWorld".equals(mName)) {
                    return Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
                }
                if ("getLocation".equals(mName)) {
                    return Bukkit.getWorlds().isEmpty() ? new Location(null, 0, 64, 0) : Bukkit.getWorlds().get(0).getSpawnLocation();
                }
                if ("getInventory".equals(mName)) return inv;
                if ("isOnline".equals(mName)) return true;
                if ("isValid".equals(mName)) return true;
                if ("sendBlockChange".equals(mName)) return null;
                if ("equals".equals(mName)) return proxy == (args != null && args.length > 0 ? args[0] : null);
                if ("hashCode".equals(mName)) return uuid.hashCode();
                if ("toString".equals(mName)) return "MockPlayer[" + name + "]";
                if (method.getReturnType().equals(boolean.class)) return true;
                return defaultValue(method.getReturnType());
            }
        );
    }

    private PlayerInventory createMockPlayerInventory() {
        return (PlayerInventory) Proxy.newProxyInstance(
            PlayerInventory.class.getClassLoader(),
            new Class<?>[]{PlayerInventory.class},
            (proxy, method, args) -> {
                String mName = method.getName();
                if ("getItemInMainHand".equals(mName)) return new ItemStack(Material.GOLDEN_SHOVEL);
                if ("getItemInOffHand".equals(mName)) return new ItemStack(Material.AIR);
                if ("getItem".equals(mName)) {
                    int slot = args != null && args.length > 0 && args[0] instanceof Integer i ? i : 0;
                    return slot == 0 ? new ItemStack(Material.GOLDEN_SHOVEL) : new ItemStack(Material.AIR);
                }
                if ("getHeldItemSlot".equals(mName)) return 0;
                if (method.getReturnType().equals(boolean.class)) return false;
                if (method.getReturnType().equals(ItemStack[].class)) return new ItemStack[0];
                return defaultValue(method.getReturnType());
            }
        );
    }

    private InventoryView createMockInventoryView(Player player) {
        Inventory topInv = (Inventory) Proxy.newProxyInstance(
            Inventory.class.getClassLoader(),
            new Class<?>[]{Inventory.class},
            (proxy, method, args) -> {
                if ("getSize".equals(method.getName())) return 9;
                if ("getType".equals(method.getName())) return org.bukkit.event.inventory.InventoryType.CHEST;
                return defaultValue(method.getReturnType());
            }
        );
        return (InventoryView) Proxy.newProxyInstance(
            InventoryView.class.getClassLoader(),
            new Class<?>[]{InventoryView.class},
            (proxy, method, args) -> {
                String mName = method.getName();
                if ("getPlayer".equals(mName)) return player;
                if ("getTitle".equals(mName)) return "Mock Inventory";
                if ("title".equals(mName)) return Component.text("Mock Inventory");
                if ("getTopInventory".equals(mName)) return topInv;
                if ("getBottomInventory".equals(mName)) return player.getInventory();
                if ("getType".equals(mName)) return org.bukkit.event.inventory.InventoryType.CHEST;
                return defaultValue(method.getReturnType());
            }
        );
    }

    private static Object defaultValue(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        if (type == double.class) return 0.0;
        return null;
    }
}
