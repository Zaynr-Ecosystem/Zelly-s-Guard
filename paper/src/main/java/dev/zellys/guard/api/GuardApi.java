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
package dev.zellys.guard.api;

import dev.zellys.guard.world.WorldProfileService;
import java.util.List;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.entity.Player;

public interface GuardApi {
    String version();
    boolean moduleEnabled(String id);
    void openHub(Player player);
    boolean mayBuild(Player player, Location location);
    boolean mayInteract(Player player, Location location);
    WorldProfileService worldProfiles();
    List<ClaimSummary> claimsOf(UUID owner);

    record ClaimSummary(String name, int locks) {
    }
}
