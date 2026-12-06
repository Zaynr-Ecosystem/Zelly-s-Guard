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

import dev.zellys.guard.common.palette.GuardPalette;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.text.Messages;
import io.papermc.paper.persistence.PersistentDataContainerView;
import java.util.Arrays;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public final class StoneItems {
    public static final NamespacedKey TIER_KEY = NamespacedKey.fromString("zellysguard:stone_tier");

    private StoneItems() {
    }

    static boolean usable(Material material) {
        return material.isBlock() && material.isItem() && !material.isAir();
    }

    public static String tierOf(ItemStack item) {
        return item == null || item.isEmpty() ? null : tierOf(item.getPersistentDataContainer());
    }

    static String tierOf(PersistentDataContainerView data) {
        return data.get(TIER_KEY, PersistentDataType.STRING);
    }

    public static ItemStack create(Translator translator, StoneTier tier, int amount) {
        ItemStack item = ItemStack.of(tier.material(), amount);
        item.editMeta(meta -> {
            meta.getPersistentDataContainer().set(TIER_KEY, PersistentDataType.STRING, tier.id());
            meta.customName(name(translator, tier));
            meta.lore(lore(translator, tier));
            if (tier.glow()) {
                meta.setEnchantmentGlintOverride(true);
            }
            NamespacedKey model = tier.itemModel().isBlank() ? null : NamespacedKey.fromString(tier.itemModel());
            if (model != null) {
                meta.setItemModel(model);
            }
        });
        return item;
    }

    public static Component name(Translator translator, StoneTier tier) {
        if (!tier.name().isBlank()) {
            return upright(MiniMessage.miniMessage().deserialize(tier.name()));
        }
        TranslationKey key = switch (tier.id()) {
            case "small" -> TranslationKey.STONE_ITEM_NAME_SMALL;
            case "medium" -> TranslationKey.STONE_ITEM_NAME_MEDIUM;
            case "large" -> TranslationKey.STONE_ITEM_NAME_LARGE;
            default -> TranslationKey.STONE_ITEM_NAME_CUSTOM;
        };
        return upright(Component.text(translator.get(key, tier.width(), tier.length()),
                Messages.role("highlight", GuardPalette.HIGHLIGHT)));
    }

    public static String label(Translator translator, StoneTier tier) {
        return PlainTextComponentSerializer.plainText().serialize(name(translator, tier));
    }

    private static List<Component> lore(Translator translator, StoneTier tier) {
        if (!tier.lore().isEmpty()) {
            return tier.lore().stream().map(line -> upright(MiniMessage.miniMessage().deserialize(line))).toList();
        }
        TranslationKey key = switch (tier.id()) {
            case "small" -> TranslationKey.STONE_ITEM_LORE_SMALL;
            case "medium" -> TranslationKey.STONE_ITEM_LORE_MEDIUM;
            case "large" -> TranslationKey.STONE_ITEM_LORE_LARGE;
            default -> TranslationKey.STONE_ITEM_LORE_CUSTOM;
        };
        return Arrays.stream(translator.get(key, tier.width(), tier.length()).split("\n"))
                .map(line -> upright(Component.text(line, Messages.color(Messages.Tone.HINT))))
                .toList();
    }

    private static Component upright(Component text) {
        return text.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }
}
