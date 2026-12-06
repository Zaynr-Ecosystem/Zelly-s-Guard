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
package dev.zellys.guard.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import dev.zellys.guard.region.TrustLevel;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GriefPreventionImporterTest {
    @TempDir
    Path claimData;

    @Test
    void readsPlayerClaimsAndSkipsAdminAndSubdivisions() throws IOException {
        UUID owner = UUID.randomUUID();
        UUID friend = UUID.randomUUID();
        Files.writeString(claimData.resolve("1.yml"), """
            Lesser Boundary Corner: world;100;60;-20
            Greater Boundary Corner: world;80;60;10
            Owner: %s
            Builders:
            - %s
            Containers: []
            Accessors:
            - public
            Managers: []
            Parent Claim ID: -1
            """.formatted(owner, friend));
        Files.writeString(claimData.resolve("2.yml"), """
            Lesser Boundary Corner: world;0;60;0
            Greater Boundary Corner: world;10;60;10
            Owner: ''
            Parent Claim ID: -1
            """);
        Files.writeString(claimData.resolve("3.yml"), """
            Lesser Boundary Corner: world;0;60;0
            Greater Boundary Corner: world;5;60;5
            Owner: %s
            Parent Claim ID: 1
            """.formatted(owner));
        Files.writeString(claimData.resolve("4.yml"), """
            Lesser Boundary Corner: broken
            Owner: %s
            """.formatted(owner));

        GriefPreventionImporter.Result result = GriefPreventionImporter.read(claimData.toFile());

        assertEquals(1, result.claims().size());
        GriefPreventionImporter.Claim claim = result.claims().get(0);
        assertEquals("world", claim.world());
        assertEquals(80, claim.minX());
        assertEquals(100, claim.maxX());
        assertEquals(-20, claim.minZ());
        assertEquals(10, claim.maxZ());
        assertEquals(owner, claim.owner());
        assertEquals(Map.of(friend, TrustLevel.BUILD), claim.trusted());
        assertEquals(2, result.skippedAdminOrSubdivision());
        assertEquals(1, result.unreadable());
    }
}
