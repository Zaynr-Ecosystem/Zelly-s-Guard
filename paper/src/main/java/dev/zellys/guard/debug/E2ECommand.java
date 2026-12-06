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
package dev.zellys.guard.debug;

import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.claim.ClaimModule;
import dev.zellys.guard.graves.GraveManager;
import dev.zellys.guard.graves.GravesModule;
import dev.zellys.guard.region.Cuboid;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionManager;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.permissions.PermissionAttachment;

final class E2ECommand {
    static final String PROPERTY = "zellys.e2e";
    private static final int TREE_MAX = 80;
    static final UUID STRANGER = UUID.fromString("00000000-0000-0000-0000-00000000e2e0");

    private final ZellysGuard plugin;
    private final Map<UUID, PermissionAttachment> attachments = new HashMap<>();

    E2ECommand(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    static boolean enabled() {
        return Boolean.getBoolean(PROPERTY);
    }

    static final List<String> VERBS = List.of("assert", "report", "bypass", "owner", "config", "expire-graves", "flag", "as");

    void run(CommandSender sender, String[] args) {
        if (args.length > 1 && "tree".equalsIgnoreCase(args[0])) {
            tree(sender, args[1], 4);
            plugin.getLogger().info("[E2E] TREE-DONE " + args[1]);
            return;
        }
        if (args.length < 1 || !(sender instanceof Player player)) {
            return;
        }
        String[] rest = Arrays.copyOfRange(args, 1, args.length);
        try {
            switch (args[0].toLowerCase(java.util.Locale.ROOT)) {
                case "assert" -> check(player, rest);
                case "report" -> report(rest);
                case "bypass" -> bypass(player, rest.length > 0 && "on".equalsIgnoreCase(rest[0]));
                case "owner" -> owner(player, rest.length > 0 && "stranger".equalsIgnoreCase(rest[0]));
                case "config" -> config(rest);
                case "expire-graves" -> graves().of(player.getUniqueId()).forEach(graves()::expire);
                case "flag" -> flag(player, rest);
                case "as" -> as(rest);
                default -> fail("e2e", "unknown verb " + args[0]);
            }
        } catch (RuntimeException ex) {
            fail(args.length > 1 ? args[1] : "e2e", ex.getClass().getSimpleName() + " " + ex.getMessage());
        }
    }

    /** Logs every command line reachable by tab completion; long value lists (materials, ...) keep one sample. */
    private void tree(CommandSender sender, String line, int depth) {
        plugin.getLogger().info("[E2E] CMD " + line);
        List<String> next = depth == 0 ? null : org.bukkit.Bukkit.getCommandMap().tabComplete(sender, line + " ");
        if (next == null || next.isEmpty()) {
            return;
        }
        if (next.size() > TREE_MAX) {
            plugin.getLogger().info("[E2E] CMD " + line + " " + next.get(0));
            return;
        }
        next.forEach(word -> tree(sender, line + " " + word, depth - 1));
    }

    private void report(String[] a) {
        String detail = String.join(" ", Arrays.copyOfRange(a, 2, a.length));
        result(a[0], "pass".equalsIgnoreCase(a[1]), detail);
    }

    private void check(Player player, String[] a) {
        String name = a[0];
        String kind = a[1];
        RegionManager regions = regions();
        switch (kind) {
            case "claim", "subclaim", "none" -> {
                Region r = regions.highestAt(at(player, a, 2));
                String found = r == null ? "nothing" : r.name();
                boolean ok = switch (kind) {
                    case "claim" -> r != null && r.name().startsWith("claim|");
                    case "subclaim" -> r != null && r.name().startsWith("subclaim|");
                    default -> r == null || !(r.name().startsWith("claim|") || r.name().startsWith("subclaim|"));
                };
                result(name, ok, found);
            }
            case "bounds" -> {
                Region r = regions.highestAt(at(player, a, 2));
                String want = a[5] + "," + a[6] + "," + a[7] + "," + a[8];
                String got = r != null && r.shape() instanceof Cuboid c ? c.minX() + "," + c.minZ() + "," + c.maxX() + "," + c.maxZ() : "nothing";
                result(name, want.equals(got), "want " + want + " got " + got);
            }
            case "block" -> {
                Material got = at(player, a, 2).getBlock().getType();
                result(name, got.name().equalsIgnoreCase(a[5]), "got " + got);
            }
            case "healthy" -> {
                List<Entity> tagged = player.getWorld().getEntities().stream().filter(e -> e.getScoreboardTags().contains(a[2])).toList();
                boolean ok = !tagged.isEmpty() && tagged.stream().allMatch(e -> e instanceof LivingEntity l && !l.isDead()
                        && l.getHealth() >= l.getAttribute(Attribute.MAX_HEALTH).getValue());
                result(name, ok, tagged.size() + " tagged");
            }
            case "health" -> {
                Player other = org.bukkit.Bukkit.getPlayerExact(a[2]);
                double max = other == null ? 0 : other.getAttribute(Attribute.MAX_HEALTH).getValue();
                result(name, other != null && (other.getHealth() >= max) == "full".equals(a[3]),
                        other == null ? "offline " + a[2] : other.getHealth() + " of " + max);
            }
            case "graves" -> {
                int n = graves().of(player.getUniqueId()).size();
                result(name, n == Integer.parseInt(a[2]), "got " + n);
            }
            case "grave-block" -> {
                List<GraveManager.Grave> own = graves().of(player.getUniqueId());
                boolean ok = !own.isEmpty() && !own.get(0).location().getBlock().getType().isAir();
                result(name, ok, own.isEmpty() ? "no grave" : own.get(0).location().getBlock().getType().name());
            }
            case "near" -> {
                double d = player.getLocation().distance(at(player, a, 2));
                result(name, d <= Double.parseDouble(a[5]), "distance " + Math.round(d));
            }
            case "holding" -> {
                Material got = player.getInventory().getItemInMainHand().getType();
                result(name, got.name().equalsIgnoreCase(a[2]), "got " + got);
            }
            case "data" -> {
                String got = at(player, a, 2).getBlock().getBlockData().getAsString();
                result(name, got.contains(a[5]), got);
            }
            case "suggest", "suggest-as-player" -> {
                PermissionAttachment att = null;
                PermissionAttachment user = null;
                if ("suggest-as-player".equals(kind)) {
                    att = player.addAttachment(plugin);
                    for (Permissions p : Permissions.values()) {
                        if (p.node().startsWith("zguard.admin") || p == Permissions.BYPASS) {
                            att.setPermission(p.node(), false);
                        }
                    }
                    user = player.addAttachment(plugin);
                    user.setPermission(Permissions.USER.node(), true);
                }
                List<String> names = plugin.guardCommand().complete(player, new String[]{""});
                if (att != null) {
                    player.removeAttachment(att);
                    player.removeAttachment(user);
                }
                result(name, names.contains(a[2]) == "present".equals(a[3]), String.join(",", names));
            }
            case "has" -> result(name, player.getInventory().contains(Material.matchMaterial(a[2])), a[2]);
            case "lacks" -> result(name, !player.getInventory().contains(Material.matchMaterial(a[2])), a[2] + " held");
            default -> fail(name, "unknown check " + kind);
        }
    }

    private void bypass(Player player, boolean on) {
        PermissionAttachment old = attachments.remove(player.getUniqueId());
        if (old != null) {
            player.removeAttachment(old);
        }
        if (!on) {
            PermissionAttachment att = player.addAttachment(plugin);
            att.setPermission(Permissions.BYPASS.node(), false);
            attachments.put(player.getUniqueId(), att);
        }
        result("bypass-" + (on ? "on" : "off"), player.hasPermission(Permissions.BYPASS.node()) == on, "");
    }

    private void owner(Player player, boolean stranger) {
        Region r = regions().highestAt(player.getLocation());
        if (r == null) {
            fail("owner", "no region here");
            return;
        }
        Region top = r.parent() == null ? r : regions().getRegion(r.parent());
        top.owners().clear();
        top.owners().add(stranger ? STRANGER : player.getUniqueId());
        ClaimModule claims = ClaimModule.of(plugin);
        if (claims != null && claims.regions().store() != null) {
            claims.regions().store().save(top);
        }
        result("owner-" + (stranger ? "stranger" : "me"), true, "");
    }

    private void flag(Player player, String[] a) {
        Region r = regions().highestAt(player.getLocation());
        r.flags().set(a[0], "true".equals(a[1]) || "false".equals(a[1]) ? Boolean.valueOf(a[1]) : a[1]);
        result("flag-" + a[0], true, a[1]);
    }

    /** Runs a command as another player: the second player of a two-player scenario. */
    private void as(String[] a) {
        Player other = org.bukkit.Bukkit.getPlayerExact(a[0]);
        if (other == null) {
            fail("as-" + a[0], "offline");
            return;
        }
        String command = String.join(" ", Arrays.copyOfRange(a, 1, a.length));
        dev.zellys.guard.thread.ThreadRouter.owner(plugin, other, () -> other.performCommand(command));
    }

    private void config(String[] a) {
        String module = a[0];
        String path = a[1];
        String value = String.join(" ", Arrays.copyOfRange(a, 2, a.length));
        var entry = plugin.schema().forModule(module).stream()
                .filter(e -> e.path().equals(path) || e.path().equals(module + "." + path)).findFirst();
        if (entry.isEmpty()) {
            fail("config-" + path, "no entry");
            return;
        }
        Object parsed = "true".equals(value) || "false".equals(value) ? Boolean.valueOf(value) : value.matches("-?\\d+") ? Integer.valueOf(value) : value;
        plugin.configFiles().set(entry.get(), parsed);
        plugin.reloadAll();
        result("config-" + path, true, value);
    }

    private Location at(Player player, String[] a, int from) {
        return new Location(player.getWorld(), Double.parseDouble(a[from]), Double.parseDouble(a[from + 1]), Double.parseDouble(a[from + 2]));
    }

    private RegionManager regions() {
        return ClaimModule.of(plugin).regions().manager();
    }

    private GraveManager graves() {
        return plugin.modules().get("graves").map(m -> ((GravesModule) m).manager()).orElseThrow();
    }

    private void result(String name, boolean ok, String detail) {
        if (ok) {
            plugin.getLogger().info("[E2E] PASS " + name);
        } else {
            fail(name, detail);
        }
    }

    private void fail(String name, String detail) {
        plugin.getLogger().info("[E2E] FAIL " + name + ": " + detail);
    }
}
