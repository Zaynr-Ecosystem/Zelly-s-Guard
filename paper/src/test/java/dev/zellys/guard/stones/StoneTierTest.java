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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import io.papermc.paper.persistence.PersistentDataContainerView;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

final class StoneTierTest {
    static StoneSettings settings(String yaml, Map<String, Object> values, List<String> invalid) throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return StoneSettings.load(values, config.getConfigurationSection("tiers"), m -> m != Material.DIAMOND, invalid::add);
    }

    static final String TWO_TIERS = """
            tiers:
              small: {material: COAL_ORE, radius: [10, 10, 10]}
              large: {material: DIAMOND_ORE, radius: ["40", "30", "40"], price: 5}
            """;

    @Test
    void parsesValidTiersAndRejectsBrokenOnes() throws Exception {
        List<String> invalid = new ArrayList<>();
        StoneSettings settings = settings(TWO_TIERS + """
                  item: {material: DIAMOND, radius: [5, 5, 5]}
                  unknown: {material: NOT_A_BLOCK, radius: [5, 5, 5]}
                  short: {material: IRON_ORE, radius: [5, 5]}
                  zero: {material: GOLD_ORE, radius: [0, 5, 5]}
                  wide: {material: LAPIS_ORE, radius: [257, 5, 5]}
                  again: {material: COAL_ORE, radius: [5, 5, 5]}
                """, Map.of(), invalid);
        assertEquals(List.of("small", "large"), List.copyOf(settings.tiers().keySet()));
        assertEquals(List.of("item", "unknown", "short", "zero", "wide", "again"), invalid);
        StoneTier large = settings.tiers().get("large");
        assertEquals(30, large.radiusY());
        assertEquals(81, large.width());
        assertEquals(5.0, large.price());
    }

    @Test
    void onlyATaggedItemCreatesAStone() throws Exception {
        StoneSettings strict = settings(TWO_TIERS, Map.of("require_tag", true), new ArrayList<>());
        StoneManager manager = new StoneManager(null, null, strict);
        assertSame(StoneManager.Placement.NORMAL, manager.placement(null, Material.COAL_ORE));
        assertSame(strict.tiers().get("small"), manager.placement("small", Material.COAL_ORE).tier());
        assertSame(StoneManager.Placement.UNKNOWN, manager.placement("gone", Material.COAL_ORE));
        assertSame(StoneManager.Placement.UNKNOWN, manager.placement("small", Material.DIAMOND_ORE));

        manager.apply(settings(TWO_TIERS, Map.of("require_tag", false), new ArrayList<>()));
        assertEquals("small", manager.placement(null, Material.COAL_ORE).tier().id());
        assertSame(StoneManager.Placement.NORMAL, manager.placement(null, Material.STONE));
    }

    @Test
    void readsTheTierTagFromTheItemData() {
        assertEquals("zellysguard:stone_tier", StoneItems.TIER_KEY.toString());
        assertEquals("small", StoneItems.tierOf(data("small")));
        assertNull(StoneItems.tierOf(data(null)));
        assertNull(StoneItems.tierOf((org.bukkit.inventory.ItemStack) null));
    }

    private static PersistentDataContainerView data(String tier) {
        return (PersistentDataContainerView) Proxy.newProxyInstance(PersistentDataContainerView.class.getClassLoader(),
                new Class<?>[] {PersistentDataContainerView.class},
                (self, method, args) -> StoneItems.TIER_KEY.equals(args[0]) ? tier : null);
    }

    @Test
    void giveAmountIsBounded() {
        assertEquals(1, StoneCommand.amount("1"));
        assertEquals(StoneCommand.MAX_GIVE, StoneCommand.amount("640"));
        assertEquals(-1, StoneCommand.amount("0"));
        assertEquals(-1, StoneCommand.amount("641"));
        assertEquals(-1, StoneCommand.amount("many"));
    }
}
