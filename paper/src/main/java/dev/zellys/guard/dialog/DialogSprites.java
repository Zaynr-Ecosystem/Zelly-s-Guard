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

import dev.zellys.guard.link.ViaVersionLink;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ObjectComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.object.ObjectContents;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Item pictures inside vanilla dialog button labels. */
public final class DialogSprites {
    /** Pixels a picture and the space after it add to a label. */
    public static final int WIDTH = 12;
    /** First protocol with object text components (1.21.9). */
    public static final int DEFAULT_MIN_PROTOCOL = 773;
    /** First protocol where item textures have their own atlas (1.21.11); older ones keep them with the blocks. */
    static final int ITEMS_ATLAS_PROTOCOL = 774;
    private static final Key BLOCKS = Key.key("minecraft", "blocks");
    private static final Key ITEMS = Key.key("minecraft", "items");

    private record Texture(String path, int minProtocol) {
    }

    /** Material to texture, from item-sprites.txt: "material texture lowest-protocol". */
    private static final Map<String, Texture> TEXTURES = load();

    private DialogSprites() {
    }

    private static Map<String, Texture> load() {
        Map<String, Texture> out = new HashMap<>();
        try (InputStream in = DialogSprites.class.getResourceAsStream("/item-sprites.txt");
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            reader.lines().filter(line -> !line.startsWith("#")).forEach(line -> {
                String[] parts = line.split(" ");
                out.put("minecraft:" + parts[0], new Texture(parts[1], Integer.parseInt(parts[2])));
            });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out;
    }

    /** The picture of an item for a client protocol (-1: the server version), null when it has no texture there. */
    static @Nullable Component sprite(@NotNull String itemId, int protocol) {
        Texture texture = TEXTURES.get(itemId);
        if (texture == null || (protocol > 0 && protocol < texture.minProtocol())) {
            return null;
        }
        boolean blocks = texture.path().startsWith("block/") || (protocol > 0 && protocol < ITEMS_ATLAS_PROTOCOL);
        return Component.object(ObjectContents.sprite(blocks ? BLOCKS : ITEMS, Key.key("minecraft", texture.path())));
    }

    /** The label with its picture in front, or unchanged when pictures are off or the client cannot draw them. */
    public static @NotNull Component decorate(@NotNull Plugin plugin, @NotNull Player player, @NotNull String itemId,
                                              @NotNull Component label) {
        if (!DialogWidth.flag(plugin, "dialog.sprites", true)) {
            return label;
        }
        int protocol = ViaVersionLink.clientProtocol(player.getUniqueId());
        if (protocol > 0 && protocol < DialogWidth.setting(plugin, "dialog.sprite_min_protocol", DEFAULT_MIN_PROTOCOL)) {
            return label;
        }
        Component picture = sprite(itemId, protocol);
        if (picture == null) {
            return label;
        }
        // No builder here: TextComponent.Builder#build() has another return type on older Paper builds (26.1).
        return Component.empty().append(picture.color(NamedTextColor.WHITE)).append(Component.space()).append(label);
    }

    public static boolean decorated(@NotNull Component label) {
        return !label.children().isEmpty() && label.children().get(0) instanceof ObjectComponent;
    }
}
