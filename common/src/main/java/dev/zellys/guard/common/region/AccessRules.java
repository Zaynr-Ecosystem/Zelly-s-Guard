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
package dev.zellys.guard.common.region;

import java.util.Set;
import java.util.UUID;

public final class AccessRules {

    private AccessRules() {
    }

    public static boolean mayBuild(Set<UUID> owners, Set<UUID> members, UUID player) {
        return owners.contains(player) || members.contains(player);
    }

    public static boolean mayAccessContainers(Set<UUID> owners, Set<UUID> members, UUID player) {
        return owners.contains(player) || members.contains(player);
    }

    public static boolean flag(Object value, boolean fallback) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof String text) {
            if (text.equalsIgnoreCase("true")) {
                return true;
            }
            if (text.equalsIgnoreCase("false")) {
                return false;
            }
        }
        return fallback;
    }
}