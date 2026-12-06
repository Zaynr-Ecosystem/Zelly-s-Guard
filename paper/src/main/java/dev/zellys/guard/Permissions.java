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
package dev.zellys.guard;

import org.bukkit.command.CommandSender;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;
import java.util.HashMap;
import java.util.Map;

public enum Permissions {
    ADMIN("zguard.admin", PermissionDefault.OP, null),
    USER("zguard.user", PermissionDefault.TRUE, null),
    ADMIN_T1("zguard.admin.t1", PermissionDefault.OP, ADMIN),
    ADMIN_T2("zguard.admin.t2", PermissionDefault.OP, ADMIN_T1),
    ADMIN_T3("zguard.admin.t3", PermissionDefault.OP, ADMIN_T2),
    ADMIN_OWNER("zguard.admin.owner", PermissionDefault.OP, ADMIN_T3),
    ADMIN_CUSTOM("zguard.admin.custom", PermissionDefault.FALSE, null),
    MODULES("zguard.modules", PermissionDefault.TRUE, null),
    GRAVES_TELEPORT("zguard.graves.teleport", PermissionDefault.TRUE, null),
    BYPASS("zguard.bypass", PermissionDefault.OP, null);

    private final String node;
    private final PermissionDefault def;
    private final Permissions parent;

    Permissions(String node, PermissionDefault def, Permissions parent) {
        this.node = node;
        this.def = def;
        this.parent = parent;
    }

    public String node() { return node; }

    public Permissions parent() { return parent; }

    public boolean has(CommandSender sender, ZellysGuard plugin) {
        if (sender == null) return false;
        if (this == USER) return sender.hasPermission(USER.node);
        if (plugin != null && plugin.guardConfig() != null && !plugin.guardConfig().adminTiersEnabled() && sender.hasPermission(ADMIN.node)) {
            return true;
        }
        return sender.hasPermission(this.node);
    }

    public static void registerAll(PluginManager pm) {
        Map<Permissions, Map<String, Boolean>> childrenMap = new HashMap<>();
        for (Permissions p : values()) {
            childrenMap.put(p, new HashMap<>());
        }

        childrenMap.get(ADMIN).put(USER.node, true);
        childrenMap.get(ADMIN_OWNER).put(ADMIN_T3.node, true);
        childrenMap.get(ADMIN_T3).put(ADMIN_T2.node, true);
        childrenMap.get(ADMIN_T2).put(ADMIN_T1.node, true);
        childrenMap.get(ADMIN_T1).put(USER.node, true);
        childrenMap.get(BYPASS).put(USER.node, true);

        for (Permissions p : values()) {
            Map<String, Boolean> children = childrenMap.get(p);
            Permission perm = pm.getPermission(p.node);
            if (perm == null) {
                perm = new Permission(p.node, p.def, children);
                try {
                    pm.addPermission(perm);
                } catch (IllegalArgumentException e) { pm.recalculatePermissionDefaults(perm); }
            }
        }
    }
}
