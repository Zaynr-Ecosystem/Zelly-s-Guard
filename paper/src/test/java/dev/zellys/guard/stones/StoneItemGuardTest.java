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

package dev.zellys.guard.stones;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.common.translation.TranslationKey;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bukkit.block.Block;
import org.bukkit.block.Crafter;
import org.bukkit.block.Furnace;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.FurnaceBurnEvent;
import org.bukkit.event.inventory.FurnaceSmeltEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareGrindstoneEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.inventory.GrindstoneInventory;
import org.bukkit.inventory.SmithingInventory;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.FurnaceInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.view.AnvilView;
import org.junit.jupiter.api.Test;
import sun.misc.Unsafe;

final class StoneItemGuardTest {
    static class Item extends ItemStack {
        @Override
        public boolean isEmpty() {
            return false;
        }

        @Override
        public ItemStack clone() {
            return this;
        }
    }

    static Item item() {
        try {
            Field field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            return (Item) ((Unsafe) field.get(null)).allocateInstance(Item.class);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    static <T> T proxy(Class<T> type, Map<String, Object> answers, List<Object[]> calls) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (self, method, args) -> {
            if (calls != null && method.getName().startsWith("set")) {
                calls.add(new Object[] {method.getName(), args == null ? null : args[0]});
            }
            if ("getItem".equals(method.getName()) && answers.get("getContents") instanceof ItemStack[] contents) {
                return contents[(int) args[0]];
            }
            if (answers.containsKey(method.getName())) {
                return answers.get(method.getName());
            }
            Class<?> returns = method.getReturnType();
            if (returns == boolean.class) {
                return false;
            }
            return returns == int.class ? 0 : null;
        }));
    }

    private final Item stone = item();
    private final Item plain = item();
    private final List<TranslationKey> notices = new ArrayList<>();
    private final StoneItemGuard guard = new StoneItemGuard(found -> found == stone, (viewer, key) -> notices.add(key));
    private final List<HumanEntity> viewers = List.of(proxy(HumanEntity.class, Map.of(), null));

    private List<Object[]> craft(ItemStack input) {
        List<Object[]> calls = new ArrayList<>();
        CraftingInventory inventory = proxy(CraftingInventory.class,
                Map.of("getMatrix", new ItemStack[] {null, input}, "getViewers", viewers), calls);
        guard.onCraft(new PrepareItemCraftEvent(inventory, proxy(InventoryView.class, Map.of(), null), false));
        return calls;
    }

    @Test
    void aStoneCannotBeCrafted() {
        List<Object[]> calls = craft(stone);
        assertEquals("setResult", calls.get(0)[0]);
        assertNull(calls.get(0)[1]);
        assertEquals(List.of(TranslationKey.STONE_CANNOT_CRAFT), notices);
        assertTrue(craft(plain).isEmpty());
    }

    private boolean crafterBlocked(ItemStack input) {
        Inventory inventory = proxy(Inventory.class, Map.of("getContents", new ItemStack[] {input}), null);
        Crafter crafter = proxy(Crafter.class, Map.of("getInventory", inventory), null);
        Block block = proxy(Block.class, Map.of("getState", crafter), null);
        CrafterCraftEvent event = new CrafterCraftEvent(block, null, plain);
        guard.onCrafter(event);
        return event.isCancelled();
    }

    @Test
    void aStoneCannotFeedACrafter() {
        assertTrue(crafterBlocked(stone));
        assertFalse(crafterBlocked(plain));
    }

    private Block furnace(ItemStack smelting) {
        FurnaceInventory inventory = proxy(FurnaceInventory.class,
                Map.of("getSmelting", smelting, "getViewers", viewers), null);
        Furnace furnace = proxy(Furnace.class, Map.of("getInventory", inventory), null);
        return proxy(Block.class, Map.of("getState", furnace), null);
    }

    private boolean burnBlocked(ItemStack smelting, ItemStack fuel) {
        FurnaceBurnEvent event = new FurnaceBurnEvent(furnace(smelting), fuel, 100);
        guard.onBurn(event);
        return event.isCancelled();
    }

    @Test
    void aStoneIsNeitherFuelNorSmeltingInput() {
        assertTrue(burnBlocked(plain, stone));
        assertTrue(burnBlocked(stone, plain));
        assertFalse(burnBlocked(plain, plain));
        FurnaceSmeltEvent smelt = new FurnaceSmeltEvent(furnace(stone), stone, plain);
        guard.onSmelt(smelt);
        assertTrue(smelt.isCancelled());
        FurnaceSmeltEvent other = new FurnaceSmeltEvent(furnace(plain), plain, plain);
        guard.onSmelt(other);
        assertFalse(other.isCancelled());
    }

    private boolean moveBlocked(ItemStack moved, Class<? extends Inventory> destination) {
        InventoryMoveItemEvent event = new InventoryMoveItemEvent(proxy(Inventory.class, Map.of(), null), moved,
                proxy(destination, Map.of(), null), true);
        guard.onHopper(event);
        return event.isCancelled();
    }

    @Test
    void hoppersCannotPushAStoneIntoAFurnace() {
        assertTrue(moveBlocked(stone, FurnaceInventory.class));
        assertFalse(moveBlocked(plain, FurnaceInventory.class));
        assertFalse(moveBlocked(stone, Inventory.class));
    }

    private boolean anvilBlocked(ItemStack first, ItemStack second) {
        AnvilInventory inventory = proxy(AnvilInventory.class,
                Map.of("getContents", new ItemStack[] {first, second}, "getViewers", viewers), null);
        AnvilView view = proxy(AnvilView.class, Map.of("getTopInventory", inventory), null);
        PrepareAnvilEvent event = new PrepareAnvilEvent(view, plain);
        guard.onAnvil(event);
        return event.getResult() == null;
    }

    @Test
    void anAnvilRenamesAStoneButNeverCombinesIt() {
        assertFalse(anvilBlocked(stone, null));
        assertTrue(anvilBlocked(stone, plain));
        assertTrue(anvilBlocked(plain, stone));
        assertFalse(anvilBlocked(plain, plain));
    }

    @Test
    void grindstoneAndSmithingResultsStayEmptyForAStone() {
        GrindstoneInventory grind = proxy(GrindstoneInventory.class,
                Map.of("getContents", new ItemStack[] {stone}, "getViewers", viewers), null);
        PrepareGrindstoneEvent grindEvent = new PrepareGrindstoneEvent(
                proxy(InventoryView.class, Map.of("getTopInventory", grind), null), plain);
        guard.onGrindstone(grindEvent);
        assertNull(grindEvent.getResult());

        SmithingInventory smith = proxy(SmithingInventory.class,
                Map.of("getContents", new ItemStack[] {stone}, "getViewers", viewers), null);
        PrepareSmithingEvent smithEvent = new PrepareSmithingEvent(
                proxy(InventoryView.class, Map.of("getTopInventory", smith), null), plain);
        guard.onSmithing(smithEvent);
        assertNull(smithEvent.getResult());

        GrindstoneInventory clean = proxy(GrindstoneInventory.class, Map.of("getContents", new ItemStack[] {plain}), null);
        PrepareGrindstoneEvent allowed = new PrepareGrindstoneEvent(
                proxy(InventoryView.class, Map.of("getTopInventory", clean), null), plain);
        guard.onGrindstone(allowed);
        assertSame(plain, allowed.getResult());
    }
}
