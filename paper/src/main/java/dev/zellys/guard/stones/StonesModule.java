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
package dev.zellys.guard.stones;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.module.GuardModule;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionsModule;
import dev.zellys.guard.storage.Database;
import dev.zellys.guard.text.Messages;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.HandlerList;

public class StonesModule implements GuardModule {
    private final ZellysGuard plugin;
    private final RegionsModule regions;
    private StoneManager manager;
    private StoneListener listener;
    private StoneItemGuard itemGuard;

    public StonesModule(ZellysGuard plugin, RegionsModule regions) {
        this.plugin = plugin;
        this.regions = regions;
    }

    @Override
    public String id() {
        return "stones";
    }

    @Override
    public void enable() {
        migrate();
        manager = new StoneManager(regions.manager(), regions.store(), load(plugin));
        listener = new StoneListener(manager, plugin::translator);
        itemGuard = new StoneItemGuard(item -> StoneItems.tierOf(item) != null,
                (viewer, key) -> Messages.send(viewer, plugin.translator(), Messages.Tone.ERROR, key));
        plugin.getServer().getPluginManager().registerEvents(listener, plugin);
        plugin.getServer().getPluginManager().registerEvents(itemGuard, plugin);
        if (plugin.guardCommand() != null) {
            plugin.guardCommand().register(new StoneCommand(plugin, manager));
        }
    }

    @Override
    public void disable() {
        if (listener != null) {
            HandlerList.unregisterAll(listener);
            listener = null;
        }
        if (itemGuard != null) {
            HandlerList.unregisterAll(itemGuard);
            itemGuard = null;
        }
    }

    @Override
    public void reload() {
        if (manager != null && plugin != null && plugin.configFiles() != null) {
            migrate();
            manager.apply(load(plugin));
        }
    }

    public StoneManager manager() {
        return manager;
    }

    static Path file(ZellysGuard plugin) {
        return plugin.configFiles().resolvePath(StoneSchema.FILE);
    }

    static StoneSettings load(ZellysGuard plugin) {
        return StoneSettings.load(plugin.configFiles().values(StoneSchema.FILE),
                YamlConfiguration.loadConfiguration(file(plugin).toFile()).getConfigurationSection("tiers"),
                StoneItems::usable,
                id -> plugin.getLogger().warning(plugin.translator().get(TranslationKey.STONES_INVALID_TIER, id)));
    }

    private void migrate() {
        try {
            StoneMigration.Result result = StoneMigration.run(file(plugin),
                    plugin.getDataFolder().toPath().resolve("backups"), this::backupRegions);
            if (result != null) {
                long stones = regions.manager().all().stream()
                        .filter(region -> region.name().startsWith(StoneManager.PREFIX)).count();
                plugin.getLogger().info(plugin.translator().get(TranslationKey.STONES_MIGRATED,
                        result.tiers(), stones, result.backup()));
            }
        } catch (Exception failure) {
            plugin.getLogger().warning(plugin.translator().get(TranslationKey.STONES_MIGRATION_FAILED, failure.getMessage()));
        }
    }

    private void backupRegions(Path folder) throws Exception {
        Database database = plugin.database();
        if (database != null && "sqlite".equals(database.kind())) {
            String target = folder.resolve("guard.db").toString().replace("'", "''");
            try (Connection connection = database.connection(); Statement statement = connection.createStatement()) {
                statement.execute("VACUUM INTO '" + target + "'");
            }
            return;
        }
        List<String> rows = regions.manager().all().stream()
                .filter(region -> region.name().startsWith(StoneManager.PREFIX))
                .map(StonesModule::describe)
                .toList();
        Files.write(folder.resolve("stone-regions.txt"), rows);
    }

    private static String describe(Region region) {
        return region.id() + " " + region.name() + " owners=" + region.owners() + " shape=" + region.shape();
    }
}
