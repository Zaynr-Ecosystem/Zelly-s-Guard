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

import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.region.Cuboid;
import dev.zellys.guard.region.Region;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public final class ClaimInfo {
    private ClaimInfo() {}

    public static boolean isClaim(Region region) {
        return region.name().startsWith("claim|") || region.name().startsWith("subclaim|");
    }

    public static final String NAME_FLAG = "display-name";

    public static String label(Region region) {
        return label(null, null, region);
    }

    public static String label(Translator t, Iterable<Region> all, Region region) {
        Object custom = region.flags().get(NAME_FLAG);
        if (custom != null && !custom.toString().isBlank()) {
            return custom.toString();
        }
        String[] parts = region.name().split("[|]");
        String owner = parts.length >= 2 ? parts[1] : region.name();
        boolean sub = region.name().startsWith("subclaim|");
        int n = 1;
        if (all != null && !region.owners().isEmpty()) {
            UUID first = region.owners().iterator().next();
            List<Region> mine = new java.util.ArrayList<>();
            for (Region r : all) {
                if (isClaim(r) && r.name().startsWith("subclaim|") == sub && r.owners().contains(first)) {
                    mine.add(r);
                }
            }
            mine.sort(Comparator.comparingLong(Region::createdAt).thenComparing(Region::name));
            n = Math.max(1, mine.indexOf(region) + 1);
        }
        if (t == null) {
            return (sub ? "Subclaim of " : "Claim of ") + owner + " #" + n;
        }
        return t.get(sub ? TranslationKey.CLAIM_DEFAULT_SUBNAME : TranslationKey.CLAIM_DEFAULT_NAME, owner, n);
    }

    public static String label(dev.zellys.guard.ZellysGuard plugin, Region region) {
        ClaimModule module = plugin == null ? null : ClaimModule.of(plugin);
        Iterable<Region> all = module != null && module.regions() != null ? module.regions().manager().all() : null;
        return label(plugin == null ? null : plugin.translator(), all, region);
    }

    public static String shown(Translator t, Iterable<Region> all, Region region) {
        if (isClaim(region)) {
            return label(t, all, region);
        }
        if (!region.name().startsWith(dev.zellys.guard.stones.StoneManager.PREFIX)) {
            return region.name();
        }
        Object custom = region.flags().get(NAME_FLAG);
        if (custom != null && !custom.toString().isBlank()) {
            return custom.toString();
        }
        String title = t == null ? "Protected area" : t.get(TranslationKey.REGION_TITLE_STONE);
        return region.shape() instanceof Cuboid c
            ? title + " " + (c.minX() + c.maxX()) / 2 + ", " + (c.minZ() + c.maxZ()) / 2
            : title;
    }

    public static String shown(dev.zellys.guard.ZellysGuard plugin, Region region) {
        ClaimModule module = plugin == null ? null : ClaimModule.of(plugin);
        Iterable<Region> all = module != null && module.regions() != null ? module.regions().manager().all() : null;
        return shown(plugin == null ? null : plugin.translator(), all, region);
    }

    /** The claim or stone a player means when typing the name the menus show for it. */
    public static Region byShownName(Translator t, Iterable<Region> all, java.util.function.Predicate<Region> allowed, String query) {
        for (Region r : all) {
            if (hasInternalName(r.name()) && allowed.test(r) && shown(t, all, r).equalsIgnoreCase(query)) {
                return r;
            }
        }
        return null;
    }

    public static boolean hasInternalName(String name) {
        return name.indexOf('|') >= 0;
    }

    public static String dimension(Translator t, org.bukkit.World world) {
        TranslationKey key = switch (world.getEnvironment()) {
            case NETHER -> TranslationKey.CLAIM_DIMENSION_NETHER;
            case THE_END -> TranslationKey.CLAIM_DIMENSION_END;
            default -> TranslationKey.CLAIM_DIMENSION_OVERWORLD;
        };
        return t.get(key);
    }

    public static String describe(Translator t, Region region) {
        return describe(t, null, region);
    }

    public static String describe(dev.zellys.guard.ZellysGuard plugin, Region region) {
        ClaimModule module = plugin == null ? null : ClaimModule.of(plugin);
        return describe(plugin.translator(), module != null && module.regions() != null ? module.regions().manager().all() : null, region);
    }

    public static String describe(Translator t, Iterable<Region> all, Region region) {
        if (!(region.shape() instanceof Cuboid c)) {
            return label(t, all, region);
        }
        return t.get(TranslationKey.CLAIM_INFO, label(t, all, region), c.world().getName() + ", " + dimension(t, c.world()), c.minX(), c.maxX(), c.minZ(), c.maxZ(), ClaimBlocks.area(c));
    }

    public static List<Region> ownedBy(Iterable<Region> all, UUID owner) {
        java.util.ArrayList<Region> owned = new java.util.ArrayList<>();
        for (Region r : all) {
            if (r.owners().contains(owner) && isClaim(r)) {
                owned.add(r);
            }
        }
        owned.sort(Comparator.comparingLong(Region::createdAt).thenComparing(Region::name));
        return owned;
    }

    public static Region find(List<Region> candidates, String query) {
        return find(null, candidates, query);
    }

    public static Region find(Translator t, List<Region> candidates, String query) {
        try {
            int index = Integer.parseInt(query);
            return index >= 1 && index <= candidates.size() ? candidates.get(index - 1) : null;
        } catch (NumberFormatException notNumber) {
            for (Region r : candidates) {
                if (label(t, candidates, r).equalsIgnoreCase(query) || label(r).equalsIgnoreCase(query) || r.name().equalsIgnoreCase(query)) {
                    return r;
                }
            }
            return null;
        }
    }
}
