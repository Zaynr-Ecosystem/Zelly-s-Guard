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
package dev.zellys.guard.region;

public enum TrustLevel {
    NONE,
    ACCESS,
    CONTAINER,
    BUILD,
    MANAGE,
    OWNER;

    public static TrustLevel parse(String text) {
        if (text == null) {
            return null;
        }
        for (TrustLevel level : values()) {
            if (level.name().equalsIgnoreCase(text.trim())) {
                return level;
            }
        }
        return null;
    }

    public static java.util.List<TrustLevel> grantable() {
        return java.util.List.of(ACCESS, CONTAINER, BUILD, MANAGE);
    }
}
