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
package dev.zellys.guard.blacklist;

import dev.zellys.guard.common.config.ConfigEntry;
import dev.zellys.guard.common.config.ConfigSchema;
import dev.zellys.guard.config.ConfigFiles;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class BlacklistSchema {
    public static final String FILE = ConfigFiles.moduleFile("blacklist");

    public volatile boolean enabled = true;
    public volatile List<String> deniedBlocks = new ArrayList<>();
    public volatile boolean notifyAdmins = true;

    public static void register(ConfigSchema schema) {
        if (schema.find(FILE, "enabled").isEmpty()) {
            schema.register(ConfigEntry.bool(FILE, "enabled", "blacklist", true).restartOnly());
        }
        schema.register(ConfigEntry.bool(FILE, "notify_admins", "blacklist", true));
        schema.register(ConfigEntry.list(FILE, "denied_blocks", "blacklist", List.of()));
    }

    public boolean isDenied(org.bukkit.Material material) {
        if (material == null) {
            return false;
        }
        for (String entry : deniedBlocks) {
            if (material.name().equalsIgnoreCase(entry) || material == org.bukkit.Material.matchMaterial(entry)) {
                return true;
            }
        }
        return false;
    }

    public void reload(Map<String, Object> values) {
        if (values == null) {
            return;
        }
        Object en = values.get("enabled");
        if (en instanceof Boolean b) {
            this.enabled = b;
        } else if (en != null) {
            this.enabled = Boolean.parseBoolean(String.valueOf(en));
        }
        Object notify = values.get("notify_admins");
        if (notify instanceof Boolean b) {
            this.notifyAdmins = b;
        } else if (notify != null) {
            this.notifyAdmins = Boolean.parseBoolean(String.valueOf(notify));
        }
        Object denied = values.get("denied_blocks");
        if (denied instanceof List<?> list) {
            List<String> parsed = new ArrayList<>(list.size());
            for (Object item : list) {
                if (item != null) {
                    String s = String.valueOf(item).trim();
                    if (!s.isEmpty()) {
                        parsed.add(s);
                    }
                }
            }
            this.deniedBlocks = List.copyOf(parsed);
        } else {
            this.deniedBlocks = List.of();
        }
    }
}
