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

import static dev.zellys.guard.stones.StoneItemGuardTest.item;
import static dev.zellys.guard.stones.StoneItemGuardTest.proxy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.region.RegionManager;
import dev.zellys.guard.region.RegionStore;
import dev.zellys.guard.storage.Database;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class StoneListenerTest {
    @TempDir
    Path tempDir;

    private final List<Object[]> drops = new ArrayList<>();
    private final RegionManager regions = new RegionManager();
    private final ItemStack held = item();
    private final ItemStack given = item();
    private String tag;
    private final List<ItemStack> dropped = new ArrayList<>();

    private World world() {
        return (World) java.lang.reflect.Proxy.newProxyInstance(World.class.getClassLoader(), new Class<?>[] {World.class},
                (self, method, args) -> switch (method.getName()) {
                    case "getName" -> "world";
                    case "getMinHeight" -> -64;
                    case "getMaxHeight" -> 320;
                    case "equals" -> self == args[0];
                    case "hashCode" -> 1;
                    case "dropItemNaturally" -> {
                        dropped.add((ItemStack) args[1]);
                        yield null;
                    }
                    default -> method.getReturnType() == boolean.class ? false : null;
                });
    }

    private final World world = world();

    private Block block(Material type) {
        return proxy(Block.class, Map.of("getType", type, "getWorld", world, "getX", 1, "getY", 64, "getZ", 1,
                "getLocation", new Location(world, 1, 64, 1)), null);
    }

    private Player player(GameMode mode) {
        return proxy(Player.class, Map.of("getUniqueId", new UUID(0, 1), "getName", "Owner", "getWorld", world,
                "getGameMode", mode), null);
    }

    private StoneListener listener() throws Exception {
        StoneSettings settings = StoneTierTest.settings(StoneTierTest.TWO_TIERS,
                Map.of("require_tag", true, "drop_on_break", true, "max_per_player", 5), new ArrayList<>());
        StoneManager manager = new StoneManager(regions, new RegionStore(new Database(null, Map.of(), null)), settings);
        Translator translator = new Translator(tempDir.resolve("lang"), "en", "?");
        return new StoneListener(manager, () -> translator, stack -> stack == held ? tag : null, tier -> given);
    }

    private void place(StoneListener listener, Player player) {
        Block block = block(Material.COAL_ORE);
        listener.onBlockPlace(new BlockPlaceEvent(block, null, block, held, player, true, EquipmentSlot.HAND));
    }

    @Test
    void aMinedOreNeverCreatesAStone() throws Exception {
        place(listener(), player(GameMode.SURVIVAL));
        assertTrue(regions.all().isEmpty());
    }

    @Test
    void breakingATaggedStoneReturnsExactlyOneTaggedItemAndNoOre() throws Exception {
        StoneListener listener = listener();
        tag = "small";
        Player player = player(GameMode.SURVIVAL);
        place(listener, player);
        assertEquals(1, regions.all().size());

        BlockBreakEvent broken = new BlockBreakEvent(block(Material.COAL_ORE), player);
        broken.setExpToDrop(3);
        listener.onBlockBreak(broken);
        assertFalse(broken.isDropItems());
        assertEquals(0, broken.getExpToDrop());
        assertEquals(List.of(given), dropped);
        assertTrue(regions.all().isEmpty());
    }

    @Test
    void anExistingRegionWithoutAMatchingStoneIsRemovedWithoutDrops() throws Exception {
        StoneListener listener = listener();
        tag = "small";
        Player player = player(GameMode.SURVIVAL);
        place(listener, player);
        BlockBreakEvent broken = new BlockBreakEvent(block(Material.EMERALD_ORE), player);
        listener.onBlockBreak(broken);
        assertFalse(broken.isDropItems());
        assertTrue(dropped.isEmpty());
        assertTrue(regions.all().isEmpty());
    }

    @Test
    void pistonsCannotMoveAStone() throws Exception {
        StoneListener listener = listener();
        tag = "small";
        place(listener, player(GameMode.SURVIVAL));
        Block stone = block(Material.COAL_ORE);
        BlockPistonExtendEvent push = new BlockPistonExtendEvent(stone, List.of(stone), BlockFace.SELF);
        listener.onPistonExtend(push);
        assertTrue(push.isCancelled());
    }
}
