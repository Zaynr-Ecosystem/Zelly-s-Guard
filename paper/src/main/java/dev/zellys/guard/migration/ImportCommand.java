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

import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.command.Subcommand;
import dev.zellys.guard.common.region.Bounds;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.region.Cuboid;
import dev.zellys.guard.region.Polygon;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionFlags;
import dev.zellys.guard.region.RegionShape;
import dev.zellys.guard.region.RegionsModule;
import dev.zellys.guard.region.TrustLevel;
import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.command.CommandSender;

public final class ImportCommand implements Subcommand {
    private static final String SOURCE = "griefprevention";
    private static final String WORLDGUARD = "worldguard";
    private final ZellysGuard plugin;

    public ImportCommand(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    @Override
    public String name() {
        return "import";
    }

    @Override
    public Permissions permission() {
        return Permissions.ADMIN;
    }

    @Override
    public boolean playerOnly() {
        return false;
    }

    @Override
    public void run(CommandSender sender, String[] args) {
        if (args.length != 1 || !(SOURCE.equalsIgnoreCase(args[0]) || WORLDGUARD.equalsIgnoreCase(args[0]))) {
            sender.sendMessage(text(TranslationKey.IMPORT_USAGE));
            return;
        }
        if (!(plugin.modules() != null && plugin.modules().get("regions").orElse(null) instanceof RegionsModule regions)
                || regions.manager() == null) {
            sender.sendMessage(text(TranslationKey.IMPORT_REGIONS_DISABLED));
            return;
        }
        if (WORLDGUARD.equalsIgnoreCase(args[0])) {
            importWorldGuard(sender, regions);
            return;
        }
        File folder = new File(new File(plugin.getDataFolder().getParentFile(), "GriefPreventionData"), "ClaimData");
        GriefPreventionImporter.Result result = GriefPreventionImporter.read(folder);
        if (result.claims().isEmpty()) {
            sender.sendMessage(text(TranslationKey.IMPORT_NOT_FOUND, folder.getPath()));
            return;
        }
        int imported = 0;
        int conflicts = 0;
        for (GriefPreventionImporter.Claim claim : result.claims()) {
            World world = plugin.getServer().getWorld(claim.world());
            if (world == null || overlaps(regions, world, claim)) {
                conflicts++;
                continue;
            }
            Set<UUID> owners = ConcurrentHashMap.newKeySet();
            owners.add(claim.owner());
            Map<UUID, TrustLevel> members = new ConcurrentHashMap<>(claim.trusted());
            long now = System.currentTimeMillis();
            OfflinePlayer owner = plugin.getServer().getOfflinePlayer(claim.owner());
            String ownerName = owner.getName() != null ? owner.getName() : claim.owner().toString();
            Region region = new Region(UUID.randomUUID(), "claim|" + ownerName + "|" + claim.minX() + "_" + claim.minZ(), 5, null,
                owners, members, new RegionFlags(),
                new Cuboid(claim.minX(), claim.minY(), claim.minZ(), claim.maxX(), world.getMaxHeight() - 1, claim.maxZ(), world),
                now, now, null);
            regions.manager().addRegion(region);
            if (regions.store() != null) {
                regions.store().save(region);
            }
            imported++;
        }
        sender.sendMessage(text(TranslationKey.IMPORT_DONE, imported, conflicts, result.skippedAdminOrSubdivision() + result.unreadable()));
    }

    private void importWorldGuard(CommandSender sender, RegionsModule regions) {
        if (!plugin.getServer().getPluginManager().isPluginEnabled("WorldGuard")) {
            sender.sendMessage(text(TranslationKey.IMPORT_WORLDGUARD_MISSING));
            return;
        }
        WorldGuardImporter.Result result = WorldGuardImporter.read(plugin.getServer().getWorlds());
        int imported = 0;
        int conflicts = 0;
        long now = System.currentTimeMillis();
        for (WorldGuardImporter.Entry entry : result.regions()) {
            if (regions.manager().findByName(entry.name()) != null || overlaps(regions, entry.shape().world(), entry.bounds())) {
                conflicts++;
                continue;
            }
            RegionFlags flags = new RegionFlags();
            entry.flags().forEach(flags::set);
            Region region = new Region(UUID.randomUUID(), entry.name(), entry.priority(), null,
                entry.owners(), entry.members(), flags, entry.shape(), now, now, null);
            regions.manager().addRegion(region);
            if (regions.store() != null) {
                regions.store().save(region);
            }
            imported++;
        }
        sender.sendMessage(text(TranslationKey.IMPORT_WORLDGUARD_DONE, imported, conflicts, result.ignored()));
    }

    static Bounds boundsOf(RegionShape shape) {
        if (shape instanceof Cuboid cuboid) {
            return cuboid.bounds();
        }
        if (shape instanceof Polygon polygon && !polygon.points().isEmpty()) {
            int minX = Integer.MAX_VALUE;
            int minZ = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE;
            int maxZ = Integer.MIN_VALUE;
            for (Location point : polygon.points()) {
                minX = Math.min(minX, point.getBlockX());
                minZ = Math.min(minZ, point.getBlockZ());
                maxX = Math.max(maxX, point.getBlockX());
                maxZ = Math.max(maxZ, point.getBlockZ());
            }
            return new Bounds(minX, polygon.minY(), minZ, maxX, polygon.maxY(), maxZ);
        }
        return null;
    }

    private static boolean overlaps(RegionsModule regions, World world, Bounds bounds) {
        for (Region existing : regions.manager().all()) {
            Bounds other = existing.shape() == null ? null : boundsOf(existing.shape());
            if (other != null && world.equals(existing.shape().world()) && other.intersects(bounds)) {
                return true;
            }
        }
        return false;
    }

    private static boolean overlaps(RegionsModule regions, World world, GriefPreventionImporter.Claim claim) {
        Bounds bounds = new Bounds(claim.minX(), claim.minY(), claim.minZ(), claim.maxX(), world.getMaxHeight() - 1, claim.maxZ());
        for (Region existing : regions.manager().all()) {
            if (existing.shape() instanceof Cuboid cuboid && cuboid.world().equals(world) && cuboid.bounds().intersects(bounds)) {
                return true;
            }
        }
        return false;
    }

    private Component text(TranslationKey key, Object... args) {
        return Component.text(plugin.translator().get(key, args));
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        if (args.length > 1) {
            return List.of();
        }
        String prefix = args.length == 0 ? "" : args[0].toLowerCase(java.util.Locale.ROOT);
        return List.of(SOURCE, WORLDGUARD).stream().filter(s -> s.startsWith(prefix)).toList();
    }
}
