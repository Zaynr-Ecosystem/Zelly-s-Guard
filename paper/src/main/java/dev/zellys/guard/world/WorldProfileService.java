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

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.world.WorldProfile;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

public class WorldProfileService {

    private final ZellysGuard plugin;
    private final File dataFolder;
    private final Map<String, WorldProfile> profilesByKey = new ConcurrentHashMap<>();
    private final Map<String, WorldProfile> profilesByLookup = new ConcurrentHashMap<>();
    private volatile Runnable afterReload = () -> { };

    public WorldProfileService(ZellysGuard plugin) {
        this(plugin, plugin != null ? plugin.getDataFolder() : new File("."));
    }

    public WorldProfileService(ZellysGuard plugin, File dataFolder) {
        this.plugin = plugin;
        this.dataFolder = dataFolder;
    }

    public synchronized void load() {
        profilesByKey.clear();
        profilesByLookup.clear();

        File configFile = dev.zellys.guard.config.ModuleLayout.configFile(dataFolder, "worlds");
        if (!configFile.exists() && plugin != null) {
            try {
                saveDefault(configFile);
            } catch (Exception ex) {
                if (plugin.getLogger() != null) {
                    plugin.getLogger().finest("Could not save default worlds/config.yml: " + ex.getMessage());
                }
            }
        }

        YamlConfiguration config = YamlConfiguration.loadConfiguration(configFile);
        if (plugin != null) {
            InputStream fallback = plugin.getResource(dev.zellys.guard.config.ModuleLayout.resourcePath("worlds"));
            if (fallback != null) {
                config.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(fallback, StandardCharsets.UTF_8)));
            }
        }

        ConfigurationSection worldsSection = config.getConfigurationSection("worlds");
        if (!config.getBoolean("enabled", true) || worldsSection == null) {
            return;
        }

        for (String key : worldsSection.getKeys(false)) {
            ConfigurationSection sec = worldsSection.getConfigurationSection(key);
            if (sec == null) {
                continue;
            }
            WorldProfile profile = parseProfile(key, sec);
            profilesByKey.put(key, profile);
            if (!profile.enabled()) {
                continue;
            }
            profilesByLookup.put(key.toLowerCase(), profile);
            if (profile.worldName() != null && !profile.worldName().isBlank()) {
                profilesByLookup.put(profile.worldName().toLowerCase(), profile);
            }
            if (profile.alias() != null && !profile.alias().isBlank()) {
                profilesByLookup.put(profile.alias().toLowerCase(), profile);
            }
        }
    }

    public void reload() {
        load();
        afterReload.run();
    }

    public void onReload(Runnable action) {
        afterReload = action;
    }

    public Optional<WorldProfile> forWorld(String worldName) {
        return profilesByKey.values().stream()
                .filter(profile -> profile.enabled() && profile.worldName().equalsIgnoreCase(worldName))
                .findFirst();
    }

    public Optional<WorldProfile> getProfile(String worldNameOrAlias) {
        if (worldNameOrAlias == null || worldNameOrAlias.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(profilesByLookup.get(worldNameOrAlias.toLowerCase()));
    }

    public WorldProfile getProfileOrDefault(String worldNameOrAlias) {
        return getProfile(worldNameOrAlias).orElseGet(() -> WorldProfile.defaultProfile(worldNameOrAlias != null ? worldNameOrAlias : "world"));
    }

    public boolean pranksAllowed(String worldName) {
        return forWorld(worldName).map(WorldProfile::allowPranks).orElse(true);
    }

    public Map<String, WorldProfile> profiles() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(profilesByKey));
    }

    public Map<String, Object> getProfileData(String worldNameOrAlias) {
        return getProfileOrDefault(worldNameOrAlias).toMap();
    }

    public Map<String, Object> findConfiguredProfileData(String worldNameOrAlias) {
        return getProfile(worldNameOrAlias).map(WorldProfile::toMap).orElseGet(Collections::emptyMap);
    }

    static WorldProfile parseProfile(String key, ConfigurationSection sec) {
        boolean enabled = sec.getBoolean("enabled", true);
        String world = sec.getString("world", key);
        String alias = sec.getString("alias", key);
        String difficulty = sec.getString("difficulty", "");
        String gameMode = sec.getString("game-mode", "");
        boolean pvp = sec.getBoolean("pvp", true);
        boolean allowPranks = sec.getBoolean("allow-pranks", true);
        boolean keepInventory = sec.getBoolean("keep-inventory", false);
        boolean explosions = sec.getBoolean("explosions", true);
        boolean mobSpawning = sec.getBoolean("mob-spawning", true);
        String respawnWorld = sec.getString("respawn-world", "");

        Double spawnX = number(sec, "spawn.x");
        Double spawnY = number(sec, "spawn.y");
        Double spawnZ = number(sec, "spawn.z");
        float spawnYaw = (float) sec.getDouble("spawn.yaw", 0.0);
        float spawnPitch = (float) sec.getDouble("spawn.pitch", 0.0);

        double borderSize = sec.getDouble("border.size", 0.0);
        double borderCenterX = sec.getDouble("border.center-x", 0.0);
        double borderCenterZ = sec.getDouble("border.center-z", 0.0);

        boolean claimsEnabled = sec.getBoolean("claims.enabled", true);
        int maxClaims = sec.getInt("claims.max-claims", 4);
        int maxClaimSize = sec.getInt("claims.max-size", 64);

        ConfigurationSection bp = sec.getConfigurationSection("blockprot-reloaded");
        boolean blockProtReloadedEnabled = bp != null ? bp.getBoolean("enabled", true) : true;
        int maxLocks = bp != null ? bp.getInt("max-locks", 0) : 0;

        return new WorldProfile(
                key,
                enabled,
                world,
                alias,
                difficulty,
                gameMode,
                pvp,
                allowPranks,
                keepInventory,
                explosions,
                mobSpawning,
                respawnWorld,
                spawnX,
                spawnY,
                spawnZ,
                spawnYaw,
                spawnPitch,
                borderSize,
                borderCenterX,
                borderCenterZ,
                claimsEnabled,
                maxClaims,
                maxClaimSize,
                blockProtReloadedEnabled,
                maxLocks
        );
    }

    private void saveDefault(File target) throws java.io.IOException {
        try (InputStream in = plugin.getResource(dev.zellys.guard.config.ModuleLayout.resourcePath("worlds"))) {
            if (in == null) {
                return;
            }
            java.nio.file.Files.createDirectories(target.toPath().getParent());
            java.nio.file.Files.copy(in, target.toPath());
        }
    }

    private static Double number(ConfigurationSection sec, String path) {
        return sec.get(path) instanceof Number value ? value.doubleValue() : null;
    }
}
