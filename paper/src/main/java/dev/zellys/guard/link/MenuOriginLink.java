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
package dev.zellys.guard.link;

import java.lang.reflect.Method;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** Reaches Nexus {@code MenuOrigins} by reflection, so Guard also runs without Nexus. */
public final class MenuOriginLink {
    private static final String CLASS = "dev.zellys.nexus.integration.MenuOrigins";

    private MenuOriginLink() {}

    /** Adopts a pending origin (for example the mod K screen) and keeps the chain alive. */
    public static void touch(Player player) {
        call("touch", new Class<?>[] {UUID.class}, player.getUniqueId());
    }

    /** Remembers that this menu chain came from another plugin ({@code zg}, {@code zn}). */
    public static void mark(Player player, String origin) {
        call("mark", new Class<?>[] {UUID.class, String.class}, player.getUniqueId(), origin);
    }

    public static boolean hasOrigin(Player player) {
        return call("peek", new Class<?>[] {UUID.class}, player.getUniqueId()) != null;
    }

    /** @return true when Nexus sent the player back to the origin; the caller must not close or reopen. */
    public static boolean returnTo(Player player) {
        return Boolean.TRUE.equals(call("returnTo", new Class<?>[] {Player.class}, player));
    }

    private static Object call(String name, Class<?>[] types, Object... args) {
        try {
            Plugin nexus = Bukkit.getServer() == null ? null : Bukkit.getPluginManager().getPlugin("ZellysNexus");
            if (nexus == null) {
                return null;
            }
            Method m = Class.forName(CLASS, true, nexus.getClass().getClassLoader()).getMethod(name, types);
            return m.invoke(null, args);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }
}
