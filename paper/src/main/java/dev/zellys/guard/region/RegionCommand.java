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

import dev.zellys.guard.link.ClaimLockBridge;
import dev.zellys.guard.claim.ClaimInfo;
import dev.zellys.guard.text.Messages;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.claim.ClaimTool;
import dev.zellys.guard.command.Subcommand;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.world.WorldProfile;
import dev.zellys.guard.link.NexusLink;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class RegionCommand implements Subcommand {
    public static final List<String> TEXT_FLAGS = List.of("greeting", "farewell");
    public static final List<String> ALLOWED_FLAGS = java.util.stream.Stream.concat(FlagRegistry.ids().stream(),
            java.util.stream.Stream.of("inherit", "greeting", "farewell")).toList();
    public static final String GLOBAL = "__global__";
    public static final List<String> FLAG_VALUES = List.of("allow", "deny", "none");

    private final ZellysGuard plugin;
    private final RegionManager manager;
    private final RegionStore store;

    public RegionCommand(ZellysGuard plugin, RegionManager manager, RegionStore store) {
        this.plugin = plugin;
        this.manager = manager;
        this.store = store;
    }

    @Override
    public String name() {
        return "region";
    }

    @Override
    public Permissions permission() {
        return Permissions.USER;
    }

    @Override
    public boolean playerOnly() {
        return false;
    }

    @Override
    public void run(CommandSender sender, String[] args) {
        if (sender instanceof Player player && NexusLink.shouldSkipAuth(player)) {
            return;
        }
        if (args.length == 0 && sender instanceof Player opener) {
            dev.zellys.guard.dialog.RegionMenuDialog.show(plugin, opener, dev.zellys.guard.dialog.DialogOrigin.NONE);
            return;
        }
        if (args.length == 0) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_USAGE, "/zg region <here|info|list|create|delete|flag|tp|sethome|show>");
            return;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "here" -> handleInfo(sender, null);
            case "info" -> handleInfo(sender, args.length > 1 ? args[1] : null);
            case "list" -> handleList(sender);
            case "create" -> handleCreate(sender, args);
            case "delete" -> handleDelete(sender, args);
            case "flag" -> handleFlag(sender, args);
            case "tp" -> handleTeleport(sender, args);
            case "sethome" -> handleSetHome(sender, args);
            case "show" -> handleShow(sender, args);
            default -> Messages.send(sender, plugin.translator(), TranslationKey.CMD_UNKNOWN);
        }
    }

    private void handleCreate(CommandSender sender, String[] args) {
        if (!Permissions.ADMIN_T2.has(sender, plugin)) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_NO_PERMISSION);
            return;
        }
        if (!(sender instanceof Player player)) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_PLAYERS_ONLY);
            return;
        }
        if (args.length < 2) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_USAGE, "/zg region create <name> [radius]");
            return;
        }
        String name = dev.zellys.guard.dialog.PiiGuard.screen(plugin, sender, args[1]);
        if (name == null) {
            return;
        }
        if (manager.findByName(name) != null) {
            Messages.send(sender, plugin.translator(), TranslationKey.REGION_EXISTS, name);
            return;
        }
        if (args.length == 2) {
            createFromSelection(player, name);
            return;
        }
        int radius;
        try {
            radius = Integer.parseInt(args[2]);
        } catch (NumberFormatException e) {
            Messages.send(sender, plugin.translator(), TranslationKey.REGION_INVALID_RADIUS);
            return;
        }
        if (radius <= 0) {
            Messages.send(sender, plugin.translator(), TranslationKey.REGION_INVALID_RADIUS);
            return;
        }
        Location center = player.getLocation();
        WorldProfile profile = ClaimTool.resolveWorldProfile(
                plugin, center.getWorld() != null ? center.getWorld().getName() : null);
        if (profile != null && !profile.claimsEnabled()) {
            Messages.send(sender, plugin.translator(), TranslationKey.CLAIM_DISABLED_WORLD);
            return;
        }
        int side = radius * 2 + 1;
        int maxSize = ClaimTool.resolveEffectiveMaxSize(plugin, profile);
        if (maxSize > 0 && side > maxSize) {
            Messages.send(sender, plugin.translator(), TranslationKey.REGION_TOO_LARGE, maxSize);
            return;
        }
        int maxPerPlayer = ClaimTool.resolveEffectiveMaxPerPlayer(plugin, profile);
        if (maxPerPlayer > 0) {
            int ownedCount = ClaimTool.countOwnedRegions(manager, player.getUniqueId(), profile != null ? center.getWorld() : null);
            if (ownedCount >= maxPerPlayer) {
                Messages.send(sender, plugin.translator(), TranslationKey.REGION_LIMIT_REACHED, maxPerPlayer);
                return;
            }
        }
        int minX = center.getBlockX() - radius;
        int maxX = center.getBlockX() + radius;
        int minZ = center.getBlockZ() - radius;
        int maxZ = center.getBlockZ() + radius;
        int minY = center.getWorld().getMinHeight();
        int maxY = center.getWorld().getMaxHeight() - 1;
        long now = System.currentTimeMillis();
        Set<UUID> owners = ConcurrentHashMap.newKeySet();
        owners.add(player.getUniqueId());
        Region region = new Region(UUID.randomUUID(), name, 10, null, owners, new ConcurrentHashMap<>(),
                new RegionFlags(), new Cuboid(minX, minY, minZ, maxX, maxY, maxZ, center.getWorld()), now, now, null);
        manager.addRegion(region);
        if (store != null) {
            store.save(region);
        }
        Messages.send(sender, plugin.translator(), TranslationKey.REGION_CREATED, name, radius);
    }

    private void handleDelete(CommandSender sender, String[] args) {
        if (!Permissions.ADMIN_T2.has(sender, plugin)) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_NO_PERMISSION);
            return;
        }
        if (args.length < 2) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_USAGE, "/zg region delete <name>");
            return;
        }
        String name = args[1];
        Region target = manager.findByName(name);
        if (target == null) {
            Messages.send(sender, plugin.translator(), TranslationKey.REGION_NOT_FOUND, name);
            return;
        }
        dev.zellys.guard.link.ClaimLockBridge.claimRemoved(target);
        manager.removeRegion(target.id());
        if (store != null) {
            store.delete(target.id());
        }
        Messages.send(sender, plugin.translator(), TranslationKey.REGION_DELETED, name);
    }

    private void handleFlag(CommandSender sender, String[] args) {
        if (!Permissions.ADMIN_T2.has(sender, plugin)) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_NO_PERMISSION);
            return;
        }
        if (args.length < 4) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_USAGE, "/zg region flag <name> <flag> <allow|deny|none>");
            return;
        }
        Region target = args[1].toLowerCase(Locale.ROOT).startsWith(GLOBAL) ? globalFor(sender, args[1]) : manager.findByName(args[1]);
        if (target == null) {
            Messages.send(sender, plugin.translator(), TranslationKey.REGION_NOT_FOUND, args[1]);
            return;
        }
        applyFlag(plugin, store, sender, target, args[2], String.join(" ", java.util.Arrays.copyOfRange(args, 3, args.length)), false);
    }

    private Region globalFor(CommandSender sender, String raw) {
        String worldName = raw.length() > GLOBAL.length() + 1 ? raw.substring(GLOBAL.length() + 1)
                : sender instanceof Player player ? player.getWorld().getName() : null;
        org.bukkit.World world = worldName == null ? null : plugin.getServer().getWorld(worldName);
        if (world == null) {
            return null;
        }
        Region existing = manager.global(world);
        if (existing != null) {
            return existing;
        }
        long now = System.currentTimeMillis();
        Region created = new Region(UUID.randomUUID(), GLOBAL + "|" + world.getName(), Integer.MIN_VALUE, null,
                ConcurrentHashMap.newKeySet(), new ConcurrentHashMap<>(), new RegionFlags(), new GlobalRegion(world), now, now, null);
        manager.addRegion(created);
        return created;
    }

    private Region accessibleRegion(Player player, String name, TrustLevel needed, Permissions adminTier) {
        java.util.function.Predicate<Region> allowed = r -> adminTier.has(player, plugin)
                || player.hasPermission(Permissions.BYPASS.node()) || manager.allows(r, player.getUniqueId(), needed);
        Region region = manager.findByName(name);
        if (region == null) {
            region = ClaimInfo.byShownName(plugin.translator(), manager.all(), allowed, name);
        }
        if (region == null || region.shape() instanceof GlobalRegion) {
            Messages.send(player, plugin.translator(), TranslationKey.REGION_NOT_FOUND, name);
            return null;
        }
        if (!allowed.test(region)) {
            Messages.send(player, plugin.translator(), TranslationKey.CMD_NO_PERMISSION);
            return null;
        }
        return region;
    }

    private void handleTeleport(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_PLAYERS_ONLY);
            return;
        }
        if (args.length < 2) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_USAGE, "/zg region tp <name>");
            return;
        }
        Region region = accessibleRegion(player, String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)), TrustLevel.ACCESS, Permissions.ADMIN_T1);
        if (region == null) {
            return;
        }
        Location target = homeOf(region);
        if (target == null) {
            Messages.send(sender, plugin.translator(), TranslationKey.REGION_NO_HOME, ClaimInfo.shown(plugin, region));
            return;
        }
        player.teleportAsync(target);
        Messages.send(sender, plugin.translator(), TranslationKey.REGION_TELEPORTED, ClaimInfo.shown(plugin, region));
    }

    private void createFromSelection(Player player, String name) {
        dev.zellys.guard.common.region.Bounds selection = dev.zellys.guard.link.WorldEditLink.selection(player);
        if (selection == null) {
            Messages.send(player, plugin.translator(), TranslationKey.REGION_NO_SELECTION);
            return;
        }
        org.bukkit.World world = player.getWorld();
        for (Region existing : manager.all()) {
            if (existing.shape() instanceof Cuboid other && other.world().equals(world) && other.bounds().intersects(selection)
                    && !existing.owners().contains(player.getUniqueId())) {
                Messages.send(player, plugin.translator(), TranslationKey.CLAIM_OVERLAP);
                return;
            }
        }
        long now = System.currentTimeMillis();
        Set<UUID> owners = ConcurrentHashMap.newKeySet();
        owners.add(player.getUniqueId());
        Region region = new Region(UUID.randomUUID(), name, 10, null, owners, new ConcurrentHashMap<>(), new RegionFlags(),
                new Cuboid(selection.minX(), selection.minY(), selection.minZ(), selection.maxX(), selection.maxY(), selection.maxZ(), world),
                now, now, null);
        manager.addRegion(region);
        if (store != null) {
            store.save(region);
        }
        Messages.send(player, plugin.translator(), TranslationKey.REGION_CREATED_SELECTION, name,
                selection.maxX() - selection.minX() + 1, selection.maxY() - selection.minY() + 1, selection.maxZ() - selection.minZ() + 1);
    }

    private void handleShow(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_PLAYERS_ONLY);
            return;
        }
        Region region = args.length > 1 ? accessibleRegion(player, String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)), TrustLevel.ACCESS, Permissions.ADMIN_T1) : manager.highestAt(player.getLocation());
        if (region == null || !(region.shape() instanceof Cuboid cuboid)) {
            if (args.length < 2) {
                Messages.send(sender, plugin.translator(), TranslationKey.REGION_NONE_HERE);
            }
            return;
        }
        dev.zellys.guard.claim.ClaimModule claims = dev.zellys.guard.claim.ClaimModule.of(plugin);
        if (dev.zellys.guard.claim.ClaimInfo.isClaim(region) && claims != null && claims.getCommand() != null) {
            claims.getCommand().showBorders(player, region);
            return;
        }
        int seconds = plugin.guardConfig() == null ? 15 : plugin.guardConfig().regionVisualizerDurationSeconds();
        String particle = plugin.guardConfig() == null ? "FLAME" : plugin.guardConfig().regionVisualizerParticle();
        dev.zellys.guard.claim.ClaimParticles.Settings b = dev.zellys.guard.claim.ClaimParticles.borders(plugin);
        dev.zellys.guard.claim.ClaimParticles.showBorders(plugin, player, cuboid,
                new dev.zellys.guard.claim.ClaimParticles.Settings(seconds, b.below(), b.above(), particle, b.step(), b.refreshTicks(), true));
        String shown = ClaimInfo.shown(plugin, region);
        Messages.send(sender, plugin.translator(), TranslationKey.REGION_SHOWN, shown, seconds);
    }

    private void handleSetHome(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_PLAYERS_ONLY);
            return;
        }
        if (args.length < 2) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_USAGE, "/zg region sethome <name>");
            return;
        }
        Region region = accessibleRegion(player, String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)), TrustLevel.MANAGE, Permissions.ADMIN_T2);
        if (region == null) {
            return;
        }
        Location at = player.getLocation();
        if (!region.shape().contains(at)) {
            Messages.send(sender, plugin.translator(), TranslationKey.REGION_HOME_OUTSIDE, ClaimInfo.shown(plugin, region));
            return;
        }
        region.flags().set("home", formatHome(at));
        if (store != null) {
            store.save(region);
        }
        Messages.send(sender, plugin.translator(), TranslationKey.REGION_HOME_SET, ClaimInfo.shown(plugin, region));
    }

    static String formatHome(Location at) {
        return at.getX() + "," + at.getY() + "," + at.getZ() + "," + at.getYaw() + "," + at.getPitch();
    }

    static Location homeOf(Region region) {
        if (!(region.shape() instanceof Cuboid cuboid) || cuboid.world() == null) {
            return null;
        }
        Object raw = region.flags().get("home");
        if (raw != null) {
            String[] parts = raw.toString().split(",");
            if (parts.length == 5) {
                try {
                    return new Location(cuboid.world(), Double.parseDouble(parts[0]), Double.parseDouble(parts[1]),
                            Double.parseDouble(parts[2]), Float.parseFloat(parts[3]), Float.parseFloat(parts[4]));
                } catch (NumberFormatException corrupt) {
                    return null;
                }
            }
        }
        int x = (cuboid.minX() + cuboid.maxX()) / 2;
        int z = (cuboid.minZ() + cuboid.maxZ()) / 2;
        int y = cuboid.world().getHighestBlockYAt(x, z) + 1;
        return new Location(cuboid.world(), x + 0.5, y, z + 0.5);
    }

    public static boolean applyFlag(
            ZellysGuard plugin,
            RegionStore store,
            CommandSender sender,
            Region region,
            String flagRaw,
            String valueRaw,
            boolean isClaim) {
        String flag = flagRaw == null ? "" : flagRaw.toLowerCase(Locale.ROOT);
        String val = valueRaw == null ? "" : valueRaw.toLowerCase(Locale.ROOT);
        if (!ALLOWED_FLAGS.contains(flag)) {
            Messages.send(sender, plugin.translator(), TranslationKey.CLAIM_FLAG_INVALID);
            return false;
        }
        if (TEXT_FLAGS.contains(flag) && !"none".equals(val)) {
            String text = dev.zellys.guard.dialog.PiiGuard.screen(plugin, sender, valueRaw == null ? "" : valueRaw.trim());
            if (text == null) {
                return false;
            }
            if (text.isEmpty() || text.length() > 256) {
                Messages.send(sender, plugin.translator(), TranslationKey.CLAIM_FLAG_INVALID);
                return false;
            }
            region.flags().set(flag, text);
            if (store != null) {
                store.save(region);
            }
            TranslationKey msg = isClaim ? TranslationKey.CLAIM_FLAG_SET : TranslationKey.REGION_FLAG_SET;
            Messages.send(sender, plugin.translator(), msg, flag, text, ClaimInfo.shown(plugin, region));
            return true;
        }
        if ("none".equals(val)) {
            region.flags().clear(flag);
            if (store != null) {
                store.save(region);
            }
            TranslationKey msg = isClaim ? TranslationKey.CLAIM_FLAG_CLEARED : TranslationKey.REGION_FLAG_CLEARED;
            sender.sendMessage(Component.text(isClaim
                    ? plugin.translator().get(msg, flag)
                    : plugin.translator().get(msg, flag, ClaimInfo.shown(plugin, region))));
            return true;
        }
        Boolean boolVal = switch (val) {
            case "allow", "true" -> Boolean.TRUE;
            case "deny", "false" -> Boolean.FALSE;
            default -> null;
        };
        if (boolVal == null) {
            Messages.send(sender, plugin.translator(), TranslationKey.CLAIM_FLAG_INVALID);
            return false;
        }
        region.flags().set(flag, boolVal);
        if (store != null) {
            store.save(region);
        }
        TranslationKey msg = isClaim ? TranslationKey.CLAIM_FLAG_SET : TranslationKey.REGION_FLAG_SET;
        sender.sendMessage(Component.text(isClaim
                ? plugin.translator().get(msg, flag, val)
                : plugin.translator().get(msg, flag, val, ClaimInfo.shown(plugin, region))));
        return true;
    }

    private void handleInfo(CommandSender sender, String name) {
        if (name != null) {
            Region region = manager.findByName(name);
            if (region == null) {
                Messages.send(sender, plugin.translator(), TranslationKey.CMD_NONE);
                return;
            }
            String worldName = region.shape() != null && region.shape().world() != null ? region.shape().world().getName() : "world";
            Messages.send(sender, plugin.translator(), TranslationKey.REGION_INFO, ClaimInfo.shown(plugin, region), worldName, String.valueOf(region.priority()));
            return;
        }
        if (!(sender instanceof Player player)) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_PLAYERS_ONLY);
            return;
        }
        List<Region> here = manager.getRegionsAt(player.getLocation());
        if (here.isEmpty()) {
            Messages.send(player, plugin.translator(), TranslationKey.REGION_NONE_HERE);
            return;
        }
        Messages.send(player, plugin.translator(), TranslationKey.REGION_LIST_HERE);
        for (Region r : here) {
            Messages.send(player, plugin.translator(), TranslationKey.REGION_LIST_ENTRY, ClaimInfo.shown(plugin, r), r.priority());
        }
    }

    private void handleList(CommandSender sender) {
        Messages.send(sender, plugin.translator(), TranslationKey.REGION_LIST);
        ClaimLockBridge locks = ClaimLockBridge.active();
        int count = 0;
        for (Region r : manager.all()) {
            if (!(sender instanceof Player p) || r.owners().contains(p.getUniqueId()) || Permissions.ADMIN_T1.has(sender, plugin)) {
                String name = ClaimInfo.shown(plugin, r);
                sender.sendMessage(locks != null && ClaimInfo.isClaim(r)
                        ? Messages.of(plugin.translator(), TranslationKey.REGION_LIST_LOCKS, name, locks.countText(r))
                        : Messages.prefixed(Component.text("- " + name, Messages.color(Messages.Tone.INFO))));
                count++;
            }
        }
        if (count == 0) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_NONE);
        }
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        boolean admin = plugin != null && Permissions.ADMIN_T2.has(sender, plugin);
        if (args.length == 1) {
            List<String> opts = admin
                    ? List.of("create", "delete", "flag", "here", "info", "list", "sethome", "show", "tp")
                    : List.of("here", "info", "list", "sethome", "show", "tp");
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return opts.stream().filter(s -> s.startsWith(prefix)).toList();
        }
        if (args.length == 2 && manager != null) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            String prefix = args[1].toLowerCase(Locale.ROOT);
            if ("info".equals(sub) || (admin && "delete".equals(sub))) {
                return manager.all().stream().filter(r -> !(r.shape() instanceof GlobalRegion)).map(Region::name).filter(s -> !ClaimInfo.hasInternalName(s))
                        .filter(s -> s.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
            }
            if (admin && "flag".equals(sub)) {
                List<String> names = new java.util.ArrayList<>(List.of(GLOBAL));
                manager.all().stream().filter(r -> !(r.shape() instanceof GlobalRegion)).map(Region::name).filter(s -> !ClaimInfo.hasInternalName(s)).forEach(names::add);
                return names.stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
            }
            if (("tp".equals(sub) || "sethome".equals(sub) || "show".equals(sub)) && sender instanceof Player player) {
                TrustLevel needed = "sethome".equals(sub) ? TrustLevel.MANAGE : TrustLevel.ACCESS;
                Permissions tier = "sethome".equals(sub) ? Permissions.ADMIN_T2 : Permissions.ADMIN_T1;
                boolean any = plugin != null && tier.has(player, plugin);
                return manager.all().stream().filter(r -> r.shape() instanceof Cuboid)
                        .filter(r -> any || manager.allows(r, player.getUniqueId(), needed)).map(Region::name).filter(s -> !ClaimInfo.hasInternalName(s))
                        .filter(s -> s.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
            }
        }
        if (admin && args.length == 3 && "flag".equalsIgnoreCase(args[0])) {
            String prefix = args[2].toLowerCase(Locale.ROOT);
            return ALLOWED_FLAGS.stream().filter(s -> s.startsWith(prefix)).toList();
        }
        if (admin && args.length == 4 && "flag".equalsIgnoreCase(args[0])) {
            if (TEXT_FLAGS.contains(args[2].toLowerCase(Locale.ROOT))) {
                return "none".startsWith(args[3].toLowerCase(Locale.ROOT)) ? List.of("none") : List.of();
            }
            String prefix = args[3].toLowerCase(Locale.ROOT);
            return FLAG_VALUES.stream().filter(s -> s.startsWith(prefix)).toList();
        }
        return List.of();
    }
}
