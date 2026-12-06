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
package dev.zellys.guard.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.world.WorldProfileEditor.Result;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorldProfileEditorTest {

    @TempDir
    Path tempDir;

    private Path file;
    private WorldProfileEditor editor;

    @BeforeEach
    void setUp() throws Exception {
        file = tempDir.resolve("modules/world/worlds/config.yml");
        Files.createDirectories(file.getParent());
        try (InputStream bundled = WorldProfileEditor.class.getResourceAsStream("/modules/worlds/config.yml")) {
            Files.copy(bundled, file);
        }
        editor = new WorldProfileEditor(tempDir.toFile());
    }

    private WorldProfileService loaded() {
        WorldProfileService service = new WorldProfileService(null, tempDir.toFile());
        service.load();
        return service;
    }

    @Test
    void everyShippedProfileKeyHasAField() {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file.toFile());
        var profile = yaml.getConfigurationSection("worlds.pvp");
        Set<String> shipped = profile.getKeys(true).stream()
                .filter(key -> !profile.isConfigurationSection(key))
                .collect(Collectors.toSet());
        Set<String> editable = Arrays.stream(ProfileField.values()).map(ProfileField::path).collect(Collectors.toSet());
        assertEquals(shipped, editable);
        var map = editor.profile("pvp").orElseThrow().toMap();
        for (ProfileField field : ProfileField.values()) {
            assertTrue(map.containsKey(field.mapKey()), field.path());
        }
    }

    @Test
    void enableAndSetAreReadByTheService() {
        assertTrue(editor.enabled());
        assertEquals(Result.OK, editor.setEnabled(false));
        assertFalse(editor.enabled());
        assertEquals(Result.OK, editor.setEnabled(true));
        assertEquals(Result.OK, editor.set("PvP", "claims.max-claims", "9"));
        assertEquals(Result.OK, editor.set("pvp", "difficulty", "easy"));
        assertEquals(Result.OK, editor.set("pvp", "spawn.x", "12"));
        assertEquals(Result.UNKNOWN_KEY, editor.set("pvp", "economy-profile", "a"));
        assertEquals(Result.OK, editor.set("pvp", "pvp", "off"));
        var profile = loaded().getProfile("world_pvp").orElseThrow();
        assertEquals(9, profile.maxClaims());
        assertEquals("EASY", profile.difficulty());
        assertEquals(12.0, profile.spawnX());
        assertEquals(Result.OK, editor.set("pvp", "spawn.x", "-"));
        assertEquals(Result.OK, editor.set("pvp", "difficulty", "-"));
        assertEquals(null, loaded().getProfile("world_pvp").orElseThrow().spawnX());
        assertEquals("", loaded().getProfile("world_pvp").orElseThrow().difficulty());
        assertFalse(profile.pvp());
    }

    @Test
    void badInputChangesNothing() throws Exception {
        String before = Files.readString(file);
        assertEquals(Result.UNKNOWN_PROFILE, editor.set("nope", "pvp", "true"));
        assertEquals(Result.UNKNOWN_KEY, editor.set("pvp", "nope", "true"));
        assertEquals(Result.BAD_VALUE, editor.set("pvp", "pvp", "maybe"));
        assertEquals(Result.BAD_VALUE, editor.set("pvp", "claims.max-claims", "-1"));
        assertEquals(Result.BAD_VALUE, editor.set("pvp", "border.size", "NaN"));
        assertEquals(Result.BAD_VALUE, editor.set("pvp", "game-mode", "GOD"));
        assertEquals(Result.BAD_ID, editor.create("a.b", ""));
        assertEquals(Result.EXISTS, editor.create("PVP", ""));
        assertEquals(before, Files.readString(file));
    }

    @Test
    void createRenameAndDelete() {
        assertEquals(Result.OK, editor.create("creative", "world_creative"));
        assertEquals("world_creative", editor.profile("creative").orElseThrow().worldName());
        assertEquals(Result.OK, editor.rename("peaceful", "calm"));
        assertEquals(8, editor.profile("calm").orElseThrow().maxClaims());
        assertEquals(Result.OK, editor.delete("creative"));
        assertEquals(Result.UNKNOWN_PROFILE, editor.delete("creative"));
        assertEquals(Set.of("pvp", "calm"), Set.copyOf(editor.ids()));
    }

    @Test
    void aWorldBelongsToOneProfile() {
        editor.setEnabled(true);
        assertEquals(Result.OK, editor.set("peaceful", "world", "world_pvp"));
        assertEquals("peaceful", editor.profileFor("world_pvp").orElseThrow());
        assertEquals("", editor.profile("pvp").orElseThrow().worldName());
        assertFalse(loaded().getProfile("world_pvp").orElseThrow().pvp());
        assertEquals(Result.OK, editor.unassign("world_pvp"));
        assertTrue(editor.profileFor("world_pvp").isEmpty());
        assertTrue(loaded().getProfile("world_pvp").isEmpty());
    }

    @Test
    void aDisabledProfileAppliesToNothing() {
        editor.setEnabled(true);
        editor.set("pvp", "enabled", "false");
        assertTrue(loaded().getProfile("world_pvp").isEmpty());
        assertTrue(loaded().profiles().containsKey("pvp"));
    }

    @Test
    void aBrokenFileIsNeverOverwritten() throws Exception {
        Files.writeString(file, "worlds: [unclosed");
        assertEquals(Result.FAILED, editor.setEnabled(true));
        assertEquals("worlds: [unclosed", Files.readString(file));
    }
}
