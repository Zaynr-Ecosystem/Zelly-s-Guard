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
package dev.zellys.guard.claim;

import dev.zellys.guard.text.Messages;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.command.Subcommand;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.link.ClaimLockBridge;
import dev.zellys.guard.link.NexusLink;
import dev.zellys.guard.dialog.ClaimLocksDialog;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionCommand;
import dev.zellys.guard.region.RegionManager;
import dev.zellys.guard.region.RegionStore;
import dev.zellys.guard.region.TrustLevel;
import dev.zellys.guard.dialog.ClaimMenuDialog;
import dev.zellys.guard.dialog.DialogOrigin;
import dev.zellys.guard.thread.ThreadRouter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class ClaimCommand implements Subcommand {
    private final ZellysGuard plugin;
    private final RegionManager regionManager;
    private final RegionStore regionStore;

    public ClaimCommand(ZellysGuard plugin, RegionManager regionManager, RegionStore regionStore) {
        this.plugin = plugin;
        this.regionManager = regionManager;
        this.regionStore = regionStore;
    }

    @Override
    public String name() {
        return "claim";
    }

    @Override
    public Permissions permission() {
        return Permissions.USER;
    }

    @Override
    public boolean playerOnly() {
        return true;
    }

    private static final java.util.List<String> HELP_SUBS = java.util.List.of(
        "menu", "wand", "create", "confirm", "cancel", "select", "list", "rename", "borders", "locate", "flags", "flag", "members",
        "trust", "untrust", "greeting", "farewell", "subdivide", "locks", "blocks", "transfer", "abandon");

    private void sendHelp(Player player) {
        java.util.List<dev.zellys.guard.text.HelpPage.Row> rows = new java.util.ArrayList<>();
        for (String sub : HELP_SUBS) {
            String example = plugin.translator().raw("help.claim_example." + sub);
            rows.add(new dev.zellys.guard.text.HelpPage.Row("/zg claim " + sub, plugin.translator().raw("help.claim." + sub),
                example != null && example.startsWith("/zg") ? plugin.translator().raw("help.example_label").replace("%s", example) : null));
        }
        dev.zellys.guard.text.HelpPage.send(player, plugin.translator(), "help.claim_title", "help.claim_hint", rows);
    }

    @Override
    public void run(CommandSender sender, String[] args) {
        Player player = (Player) sender;
        if (NexusLink.shouldSkipAuth(player)) {
            return;
        }
        if (args.length == 0) {
            ClaimMenuDialog.show(plugin, player, DialogOrigin.NONE);
            return;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "help" -> sendHelp(player);
            case "wand" -> handleWand(player);
            case "create" -> handleCreate(player);
            case "confirm" -> handleConfirm(player);
            case "cancel" -> cancelSelection(plugin, player);
            case "select" -> handleSelect(player, args);
            case "abandon" -> withClaim(player, args, 1, c -> ClaimMenuDialog.confirmAbandon(plugin, player, c, DialogOrigin.NONE));
            case "trust" -> handleTrust(player, args);
            case "untrust" -> handleUntrust(player, args);
            case "members", "trustlist" -> withClaim(player, args, 1, c -> handleMembers(player, c));
            case "subdivide" -> handleSubdivide(player);
            case "flag" -> handleFlag(player, args);
            case "flags" -> withClaim(player, args, 1, c -> ClaimMenuDialog.showFlags(plugin, player, c, DialogOrigin.NONE));
            case "list" -> handleList(player);
            case "locks" -> handleLocks(player, args);
            case "blocks" -> handleBlocks(player, args);
            case "borders" -> withClaim(player, args, 1, c -> showBorders(player, c));
            case "locate" -> withClaim(player, args, 1, c -> locate(player, c));
            case "rename" -> handleRename(player, args);
            case "transfer" -> handleTransfer(player, args);
            case "greeting", "farewell" -> handleAnnounce(player, sub, args);
            case "menu", "settings" -> withClaim(player, args, 1, c -> ClaimMenuDialog.show(plugin, player, c, DialogOrigin.NONE));
            default -> Messages.send(player, plugin.translator(), TranslationKey.CMD_UNKNOWN);
        }
    }

    private void handleWand(Player player) {
        Material wand = ClaimTool.resolveToolMaterial(plugin);
        if (!ClaimTool.hasWand(plugin, player)) {
            player.getInventory().addItem(ClaimTool.wandItem(plugin));
        }
        Messages.send(player, plugin.translator(), TranslationKey.CLAIM_WAND_GIVEN, wand.name());
        Messages.send(player, plugin.translator(), TranslationKey.CLAIM_CREATE_HINT);
    }

    private void handleCreate(Player player) {
        handleWand(player);
    }

    public void confirm(Player player) {
        handleConfirm(player);
    }

    private void handleConfirm(Player player) {
        ClaimModule module = ClaimModule.of(plugin);
        ClaimSession session = module != null && module.tool() != null ? module.tool().getSession(player) : null;
        if (session == null || session.getFirstPoint() == null || session.getSecondPoint() == null) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_CONFIRM_NONE);
            return;
        }
        if (System.currentTimeMillis() - session.getLastInteractTime() > ClaimTool.SELECTION_TTL_MS) {
            session.reset();
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_CONFIRM_EXPIRED);
            return;
        }
        Location a = session.getFirstPoint();
        Location b = session.getSecondPoint();
        if (ClaimTool.tooFar(plugin, player, a, b)) {
            return;
        }
        if (ClaimTool.createClaimFromCorners(plugin, regionManager, regionStore, player, a, b)) {
            session.reset();
            if (module.visualizer() != null) {
                module.visualizer().clearVisualization(player);
            }
            ClaimTool.removeWandAfterUse(plugin, player);
            ClaimTool.showDone(plugin, player);
        }
    }

    public static void cancelSelection(ZellysGuard plugin, Player player) {
        ClaimModule module = ClaimModule.of(plugin);
        if (module != null && module.tool() != null) {
            ClaimSession session = module.tool().getSession(player);
            session.reset();
            session.stopResize();
            session.setSubdivide(false);
        }
        if (module != null && module.visualizer() != null) {
            module.visualizer().clearVisualization(player);
        }
        ClaimParticles.stop(player);
        ClaimTool.removeWandAfterUse(plugin, player);
        Messages.send(player, plugin.translator(), TranslationKey.CLAIM_SELECTION_CANCELLED);
    }

    public List<Region> manageableClaims(Player player) {
        List<Region> list = new ArrayList<>();
        for (Region r : regionManager.all()) {
            if (ClaimInfo.isClaim(r) && (r.owners().contains(player.getUniqueId()) || r.levelOf(player.getUniqueId()) == TrustLevel.MANAGE)) {
                list.add(r);
            }
        }
        list.sort(java.util.Comparator.comparingLong(Region::createdAt).thenComparing(Region::name));
        return list;
    }

    public void withClaim(Player player, String[] args, int from, java.util.function.Consumer<Region> action) {
        if (args.length > from) {
            Region match = ClaimInfo.find(plugin.translator(), manageableClaims(player),
                String.join(" ", java.util.Arrays.copyOfRange(args, from, args.length)));
            if (match == null) {
                Messages.send(player, plugin.translator(), TranslationKey.CLAIM_SELECT_INVALID);
                return;
            }
            action.accept(match);
            return;
        }
        Region here = findManagedClaim(player);
        if (here != null) {
            action.accept(here);
            return;
        }
        ClaimMenuDialog.showSelector(plugin, player, DialogOrigin.NONE, (p, c) -> action.accept(c));
    }

    public void showBorders(Player player, Region claim) {
        if (!(claim.shape() instanceof dev.zellys.guard.region.Cuboid cuboid)) {
            return;
        }
        if (!player.getWorld().equals(cuboid.world())) {
            locate(player, claim);
            return;
        }
        ClaimParticles.Settings settings = ClaimParticles.borders(plugin);
        ClaimParticles.showBorders(plugin, player, cuboid, settings);
        Messages.send(player, plugin.translator(), TranslationKey.CLAIM_BORDERS_SHOWN, ClaimInfo.label(plugin, claim), settings.seconds());
    }

    public void locate(Player player, Region claim) {
        if (!(claim.shape() instanceof dev.zellys.guard.region.Cuboid cuboid)) {
            return;
        }
        ClaimParticles.Settings settings = ClaimParticles.locate(plugin);
        Location centre = ClaimParticles.centre(cuboid);
        String dimension = ClaimInfo.dimension(plugin.translator(), cuboid.world());
        if (player.getWorld().equals(cuboid.world())) {
            ClaimParticles.showBeam(plugin, player, cuboid, settings);
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_LOCATE_SHOWN, ClaimInfo.label(plugin, claim),
                centre.getBlockX(), centre.getBlockY(), centre.getBlockZ(), (int) Math.round(centre.distance(player.getLocation())),
                dimension, settings.seconds());
        } else {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_LOCATE_OTHER_WORLD, ClaimInfo.label(plugin, claim),
                centre.getBlockX(), centre.getBlockY(), centre.getBlockZ(), cuboid.world().getName(), dimension);
        }
    }

    private void handleRename(Player player, String[] args) {
        if (args.length < 2) {
            Messages.send(player, plugin.translator(), TranslationKey.CMD_USAGE, "/zg claim rename <name|reset>");
            return;
        }
        String name = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)).trim();
        withClaim(player, new String[0], 0, c -> rename(player, c, name));
    }

    public boolean rename(Player player, Region claim, String name) {
        int max = plugin.guardConfig() == null ? 32 : plugin.guardConfig().claimsInt("names.max_length", 32);
        String screened = dev.zellys.guard.dialog.PiiGuard.screen(plugin, player, name);
        if (screened == null) {
            return false;
        }
        String clean = screened.replaceAll("[&§<>|]", "").trim();
        if (clean.isEmpty() || clean.length() > max) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_RENAME_INVALID, max);
            return false;
        }
        if ("reset".equalsIgnoreCase(clean)) {
            claim.flags().clear(ClaimInfo.NAME_FLAG);
        } else {
            claim.flags().set(ClaimInfo.NAME_FLAG, clean);
        }
        if (regionStore != null) {
            regionStore.save(claim);
        }
        Messages.send(player, plugin.translator(), TranslationKey.CLAIM_RENAMED, ClaimInfo.label(plugin, claim));
        return true;
    }

    private void handleTransfer(Player player, String[] args) {
        if (args.length < 2) {
            Messages.send(player, plugin.translator(), TranslationKey.CMD_USAGE, "/zg claim transfer <player>");
            return;
        }
        withClaim(player, new String[0], 0, c -> resolveTargetPlayer(player, args[1], (id, name) -> transfer(player, c, id, name)));
    }

    public boolean transfer(Player actor, Region claim, UUID targetId, String name) {
        boolean bypass = actor.hasPermission(Permissions.BYPASS.node());
        if (!(bypass || claim.owners().contains(actor.getUniqueId())) || claim.owners().contains(targetId)) {
            Messages.send(actor, plugin.translator(), TranslationKey.CLAIM_TRANSFER_DENIED);
            return false;
        }
        ClaimBlocks blocks = ClaimModule.blocks(plugin);
        if (!bypass && blocks != null && blocks.enabled() && claim.shape() instanceof dev.zellys.guard.region.Cuboid c
                && ClaimBlocks.area(c) > blocks.available(regionManager, targetId)) {
            Messages.send(actor, plugin.translator(), TranslationKey.CLAIM_BLOCKS_INSUFFICIENT, ClaimBlocks.area(c),
                Math.max(0, blocks.available(regionManager, targetId)));
            return false;
        }
        java.util.Set<UUID> previous = java.util.Set.copyOf(claim.owners());
        claim.owners().clear();
        claim.owners().add(targetId);
        claim.trust().remove(targetId);
        ClaimNames names = ClaimModule.names(plugin);
        if (names != null) {
            names.remember(targetId, name);
        }
        if (regionStore != null) {
            regionStore.save(claim);
        }
        Messages.send(actor, plugin.translator(), TranslationKey.CLAIM_TRANSFERRED, ClaimInfo.label(plugin, claim), name);
        ClaimLockBridge.claimTransferred(plugin, actor, claim, previous, targetId);
        return true;
    }

    private void handleLocks(Player player, String[] args) {
        if (ClaimLockBridge.active() == null) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_LOCKS_UNAVAILABLE);
            return;
        }
        if (args.length > 1 && "open".equalsIgnoreCase(args[1])) {
            int[] at = new int[3];
            try {
                for (int i = 0; i < 3; i++) {
                    at[i] = Integer.parseInt(args[i + 2]);
                }
            } catch (NumberFormatException | ArrayIndexOutOfBoundsException invalid) {
                Messages.send(player, plugin.translator(), TranslationKey.CMD_USAGE, "/zg claim locks open <x> <y> <z> [claim]");
                return;
            }
            withClaim(player, args, 5, c -> ClaimLocksDialog.open(plugin, player, c, 0, DialogOrigin.NONE,
                    new org.bukkit.Location(c.shape().world(), at[0], at[1], at[2])));
            return;
        }
        if (args.length > 1 && "strangers".equalsIgnoreCase(args[1])) {
            withClaim(player, args, 2, c -> ClaimLocksDialog.confirmRemoveStrangers(plugin, player, c, 0, DialogOrigin.NONE));
            return;
        }
        withClaim(player, args, 1, c -> ClaimLocksDialog.show(plugin, player, c, 0, DialogOrigin.NONE));
    }

    private void handleAnnounce(Player player, String kind, String[] args) {
        if (args.length < 2) {
            Messages.send(player, plugin.translator(), TranslationKey.CMD_USAGE, "/zg claim " + kind + " <text|on|off>");
            return;
        }
        String text = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)).trim();
        withClaim(player, new String[0], 0, c -> setAnnounce(player, c, kind, text));
    }

    public boolean setAnnounce(Player player, Region claim, String kind, String text) {
        var cfg = plugin.guardConfig();
        if (cfg != null && !cfg.claimsBool("greetings.enabled", true)) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_GREETINGS_UNAVAILABLE);
            return false;
        }
        String toggle = kind + "-enabled";
        if ("off".equalsIgnoreCase(text) || "on".equalsIgnoreCase(text)) {
            claim.flags().set(toggle, "on".equalsIgnoreCase(text));
        } else {
            int max = cfg == null ? 64 : cfg.claimsInt("greetings.max_length", 64);
            text = dev.zellys.guard.dialog.PiiGuard.screen(plugin, player, text);
            if (text == null) {
                return false;
            }
            String value = cfg != null && !cfg.claimsBool("greetings.allow_colors", true)
                ? text.replaceAll("[&§][0-9a-fk-orA-FK-OR]", "") : text;
            if (value.isBlank() || value.length() > max) {
                Messages.send(player, plugin.translator(), TranslationKey.CLAIM_GREETING_TOO_LONG, max);
                return false;
            }
            claim.flags().set(kind, value);
            claim.flags().set(toggle, true);
        }
        if (regionStore != null) {
            regionStore.save(claim);
        }
        boolean on = claim.flags().bool(toggle, true) && claim.flags().get(kind) != null;
        Messages.send(player, plugin.translator(), "greeting".equals(kind) ? TranslationKey.CLAIM_GREETING_UPDATED : TranslationKey.CLAIM_FAREWELL_UPDATED,
            plugin.translator().get(on ? TranslationKey.CLAIM_STATE_ON : TranslationKey.CLAIM_STATE_OFF));
        return true;
    }

    private List<Region> managedClaims(Player player) {
        return ClaimInfo.ownedBy(regionManager.all(), player.getUniqueId());
    }

    public List<Region> ownedClaims(Player player) {
        return managedClaims(player);
    }

    public void select(Player player, Region claim) {
        ClaimModule module = ClaimModule.of(plugin);
        if (module != null && module.tool() != null) {
            module.tool().getSession(player).setSelectedClaim(claim.id());
        }
        Messages.send(player, plugin.translator(), TranslationKey.CLAIM_SELECTED, ClaimInfo.label(plugin, claim));
    }

    private void handleSelect(Player player, String[] args) {
        if (args.length < 2) {
            handleList(player);
            return;
        }
        Region match = ClaimInfo.find(plugin.translator(), manageableClaims(player), String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)));
        if (match == null) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_SELECT_INVALID);
            return;
        }
        select(player, match);
    }

    private void handleFlag(Player player, String[] args) {
        if (args.length < 3) {
            Messages.send(player, plugin.translator(), TranslationKey.CMD_USAGE, "/zg claim flag <flag> <allow|deny|none>");
            return;
        }
        withClaim(player, new String[0], 0, target ->
            RegionCommand.applyFlag(plugin, regionStore, player, target, args[1], String.join(" ", java.util.Arrays.copyOfRange(args, 2, args.length)), true));
    }

    public boolean abandon(Player player, Region target) {
        if (!(target.owners().contains(player.getUniqueId()) || player.hasPermission(Permissions.BYPASS.node()))) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_TRANSFER_DENIED);
            return false;
        }
        ClaimExpiry.removeWithChildren(regionManager, regionStore, target);
        Messages.send(player, plugin.translator(), TranslationKey.CLAIM_ABANDONED);
        return true;
    }

    private void handleTrust(Player player, String[] args) {
        if (args.length < 2) {
            Messages.send(player, plugin.translator(), TranslationKey.CMD_USAGE, "/zg claim trust <player> [access|container|build|manage]");
            return;
        }
        TrustLevel level = args.length >= 3 ? TrustLevel.parse(args[2]) : defaultLevel();
        if (level == null || !TrustLevel.grantable().contains(level)) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_TRUST_INVALID);
            return;
        }
        withClaim(player, new String[0], 0, target ->
            resolveTargetPlayer(player, args[1], (targetId, displayName) -> setTrust(player, target, targetId, displayName, level)));
    }

    public boolean setTrust(Player actor, Region target, UUID targetId, String displayName, TrustLevel level) {
        if (!mayChange(actor, target, targetId, level)) {
            Messages.send(actor, plugin.translator(), TranslationKey.CLAIM_TRUST_DENIED);
            return false;
        }
        if (level == TrustLevel.NONE) {
            target.trust().remove(targetId);
        } else {
            target.trust().put(targetId, level);
            ClaimNames names = ClaimModule.names(plugin);
            if (names != null) {
                names.remember(targetId, displayName);
            }
        }
        if (regionStore != null) {
            regionStore.save(target);
        }
        if (level == TrustLevel.NONE) {
            Messages.send(actor, plugin.translator(), TranslationKey.CLAIM_UNTRUSTED, displayName);
        } else {
            Messages.send(actor, plugin.translator(), TranslationKey.CLAIM_TRUST_SET, displayName, level.name());
        }
        return true;
    }

    private boolean mayChange(Player actor, Region target, UUID targetId, TrustLevel level) {
        if (target.owners().contains(targetId)) {
            return false;
        }
        if (actor.hasPermission(Permissions.BYPASS.node()) || target.owners().contains(actor.getUniqueId())) {
            return true;
        }
        return target.levelOf(actor.getUniqueId()) == TrustLevel.MANAGE
                && level != TrustLevel.MANAGE
                && target.levelOf(targetId) != TrustLevel.MANAGE;
    }

    private TrustLevel defaultLevel() {
        TrustLevel level = plugin != null && plugin.guardConfig() != null
                ? TrustLevel.parse(plugin.guardConfig().claimsDefaultTrust()) : null;
        return level == null || !TrustLevel.grantable().contains(level) ? TrustLevel.BUILD : level;
    }

    private void handleUntrust(Player player, String[] args) {
        if (args.length < 2) {
            Messages.send(player, plugin.translator(), TranslationKey.CMD_USAGE, "/zg claim untrust <player>");
            return;
        }
        withClaim(player, new String[0], 0, target ->
            resolveTargetPlayer(player, args[1], (targetId, displayName) -> setTrust(player, target, targetId, displayName, TrustLevel.NONE)));
    }

    private void handleMembers(Player player, Region target) {
        Messages.send(player, plugin.translator(), TranslationKey.CLAIM_MEMBERS, ClaimInfo.label(plugin, target));
        if (target.trust().isEmpty()) {
            Messages.send(player, plugin.translator(), Messages.Tone.HINT, TranslationKey.CMD_NONE);
            return;
        }
        for (java.util.Map.Entry<UUID, TrustLevel> entry : target.trust().entrySet()) {
            Messages.send(player, plugin.translator(), Messages.Tone.INFO, TranslationKey.CLAIM_MEMBER_LINE,
                nameOf(plugin, entry.getKey()), ClaimMenuDialog.levelName(plugin.translator(), entry.getValue()));
        }
    }

    private void handleSubdivide(Player player) {
        ClaimModule module = ClaimModule.of(plugin);
        if (module == null || module.tool() == null) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_SELECT_PROMPT);
            return;
        }
        ClaimSession session = module.tool().getSession(player);
        session.reset();
        session.stopResize();
        session.setSubdivide(!session.isSubdivide());
        Messages.send(player, plugin.translator(), session.isSubdivide() ? TranslationKey.CLAIM_SUBDIVIDE_ON : TranslationKey.CLAIM_SUBDIVIDE_OFF);
    }

    public static String nameOf(ZellysGuard plugin, UUID id) {
        OfflinePlayer offline = Bukkit.getServer() != null ? Bukkit.getOfflinePlayer(id) : null;
        if (offline != null && offline.getName() != null) {
            return offline.getName();
        }
        ClaimNames names = ClaimModule.names(plugin);
        String known = names != null ? names.get(id) : null;
        return known != null ? known : id.toString();
    }

    private void handleBlocks(Player player, String[] args) {
        ClaimBlocks blocks = ClaimModule.blocks(plugin);
        if (blocks == null || !blocks.enabled()) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_BLOCKS_DISABLED);
            return;
        }
        if (args.length >= 2 && ("give".equalsIgnoreCase(args[1]) || "take".equalsIgnoreCase(args[1]))) {
            if (!Permissions.ADMIN_T2.has(player, plugin)) {
                Messages.send(player, plugin.translator(), TranslationKey.CMD_NO_PERMISSION);
                return;
            }
            if (args.length < 4) {
                Messages.send(player, plugin.translator(), TranslationKey.CMD_USAGE, "/zg claim blocks <give|take> <player> <amount>");
                return;
            }
            int amount;
            try {
                amount = Integer.parseInt(args[3]);
            } catch (NumberFormatException e) {
                amount = -1;
            }
            if (amount <= 0) {
                Messages.send(player, plugin.translator(), TranslationKey.CLAIM_BLOCKS_INVALID_AMOUNT);
                return;
            }
            int delta = "give".equalsIgnoreCase(args[1]) ? amount : -amount;
            resolveTargetPlayer(player, args[2], (targetId, displayName) -> {
                blocks.adjustBonus(targetId, delta);
                Messages.send(player, plugin.translator(), TranslationKey.CLAIM_BLOCKS_ADJUSTED,
                        displayName, delta, blocks.total(targetId));
            });
            return;
        }
        if (args.length >= 2) {
            if (!Permissions.ADMIN_T1.has(player, plugin)) {
                Messages.send(player, plugin.translator(), TranslationKey.CMD_NO_PERMISSION);
                return;
            }
            resolveTargetPlayer(player, args[1], (targetId, displayName) -> sendBlocks(player, blocks, targetId));
            return;
        }
        sendBlocks(player, blocks, player.getUniqueId());
    }

    private void sendBlocks(Player viewer, ClaimBlocks blocks, UUID target) {
        int used = ClaimBlocks.used(regionManager, target);
        int total = blocks.total(target);
        Messages.send(viewer, plugin.translator(), TranslationKey.CLAIM_BLOCKS_STATUS, Math.max(0, total - used), used, total);
    }

    private void resolveTargetPlayer(Player actor, String name, java.util.function.BiConsumer<UUID, String> callback) {
        org.bukkit.Server server = plugin != null && plugin.getServer() != null ? plugin.getServer() : Bukkit.getServer();
        if (server != null) {
            Player online = server.getPlayerExact(name);
            if (online != null) {
                callback.accept(online.getUniqueId(), online.getName());
                return;
            }
            OfflinePlayer cached = server.getOfflinePlayerIfCached(name);
            if (cached != null) {
                callback.accept(cached.getUniqueId(), cached.getName() != null ? cached.getName() : name);
                return;
            }
        }
        if (plugin != null && plugin.getServer() != null && plugin.getServer().getAsyncScheduler() != null) {
            ThreadRouter.async(plugin, () -> {
                OfflinePlayer resolved = Bukkit.getOfflinePlayer(name);
                UUID id = resolved.getUniqueId();
                String resolvedName = resolved.getName() != null ? resolved.getName() : name;
                ThreadRouter.owner(plugin, actor, () -> {
                    if (actor.isOnline()) {
                        callback.accept(id, resolvedName);
                    }
                });
            });
            return;
        }
        OfflinePlayer targetPlayer = Bukkit.getOfflinePlayer(name);
        callback.accept(targetPlayer.getUniqueId(), targetPlayer.getName() != null ? targetPlayer.getName() : name);
    }

    private void handleList(Player player) {
        List<Region> owned = managedClaims(player);
        ClaimBlocks blocks = ClaimModule.blocks(plugin);
        String total = blocks != null && blocks.enabled() ? String.valueOf(blocks.total(player.getUniqueId())) : "∞";
        Messages.send(player, plugin.translator(), TranslationKey.CLAIM_LIST_HEADER, ClaimBlocks.used(regionManager, player.getUniqueId()), total);
        if (owned.isEmpty()) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_FIRST_CLAIM_HINT);
            return;
        }
        int index = 1;
        for (Region r : owned) {
            player.sendMessage(Messages.prefixed(Component.text(index + ". " + ClaimInfo.describe(plugin, r), Messages.color(Messages.Tone.INFO)))
                    .clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/zg claim select " + index))
                    .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(Component.text(plugin.translator().get(TranslationKey.CLAIM_LIST_SELECT)))));
            index++;
        }
    }

    public Region findManagedClaim(Player player) {
        boolean bypass = player.hasPermission(Permissions.BYPASS.node());
        Region best = null;
        for (Region r : regionManager.getRegionsAt(player.getLocation())) {
            boolean claimLike = r.name().startsWith("claim|") || r.name().startsWith("subclaim|");
            if (claimLike && (bypass || regionManager.allows(r, player.getUniqueId(), TrustLevel.MANAGE))
                    && (best == null || r.priority() > best.priority())) {
                best = r;
            }
        }
        if (best == null) {
            ClaimModule module = ClaimModule.of(plugin);
            UUID chosen = module != null && module.tool() != null ? module.tool().getSession(player).getSelectedClaim() : null;
            Region picked = chosen == null ? null : regionManager.getRegion(chosen);
            if (picked != null && ClaimInfo.isClaim(picked) && (bypass || regionManager.allows(picked, player.getUniqueId(), TrustLevel.MANAGE))) {
                best = picked;
            }
        }
        return best;
    }

    private static final List<String> CLAIM_ARG_SUBS = List.of("select", "abandon", "members", "flags", "borders", "locate", "locks", "menu", "settings");

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            return List.of("abandon", "blocks", "borders", "cancel", "confirm", "create", "farewell", "flag", "flags", "greeting", "help", "list", "locate",
                    "locks", "members", "menu", "rename", "select", "settings", "subdivide", "transfer", "trust", "untrust", "wand").stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length >= 2 && CLAIM_ARG_SUBS.contains(args[0].toLowerCase(Locale.ROOT)) && sender instanceof Player p && regionManager != null) {
            String prefix = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)).toLowerCase(Locale.ROOT);
            List<String> out = new ArrayList<>();
            List<Region> mine = manageableClaims(p);
            for (int i = 0; i < mine.size(); i++) {
                out.add(String.valueOf(i + 1));
                out.add(ClaimInfo.label(plugin.translator(), mine, mine.get(i)));
            }
            if ("locks".equalsIgnoreCase(args[0])) {
                out.add("strangers");
                out.add("open");
            }
            int skip = args.length - 2;
            return out.stream().filter(n -> n.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .map(n -> n.split(" ", -1)).filter(w -> w.length > skip)
                    .map(w -> String.join(" ", java.util.Arrays.copyOfRange(w, skip, w.length))).distinct().toList();
        }
        if (args.length == 2 && ("greeting".equalsIgnoreCase(args[0]) || "farewell".equalsIgnoreCase(args[0]))) {
            return List.of("on", "off").stream().filter(v -> v.startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 2 && "transfer".equalsIgnoreCase(args[0]) && Bukkit.getServer() != null) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 2 && ("trust".equalsIgnoreCase(args[0]) || "untrust".equalsIgnoreCase(args[0]))) {
            if (Bukkit.getServer() == null) {
                return List.of();
            }
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 3 && "trust".equalsIgnoreCase(args[0])) {
            String prefix = args[2].toLowerCase(Locale.ROOT);
            return TrustLevel.grantable().stream().map(l -> l.name().toLowerCase(Locale.ROOT)).filter(s -> s.startsWith(prefix)).toList();
        }
        if (args.length == 2 && "blocks".equalsIgnoreCase(args[0]) && Permissions.ADMIN_T2.has(sender, plugin)) {
            return List.of("give", "take").stream().filter(s -> s.startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 3 && "blocks".equalsIgnoreCase(args[0]) && Permissions.ADMIN_T2.has(sender, plugin) && Bukkit.getServer() != null) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(args[2].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 2 && "flag".equalsIgnoreCase(args[0])) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return RegionCommand.ALLOWED_FLAGS.stream().filter(s -> s.startsWith(prefix)).toList();
        }
        if (args.length == 3 && "flag".equalsIgnoreCase(args[0])) {
            String prefix = args[2].toLowerCase(Locale.ROOT);
            if (RegionCommand.TEXT_FLAGS.contains(args[1].toLowerCase(Locale.ROOT))) {
                return "none".startsWith(prefix) ? List.of("none") : List.of();
            }
            return RegionCommand.FLAG_VALUES.stream().filter(s -> s.startsWith(prefix)).toList();
        }
        return List.of();
    }
}