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
package dev.zellys.guard.graves;

import dev.zellys.guard.text.ConsoleLines;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.world.WorldProfile;
import dev.zellys.guard.thread.ThreadRouter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public class GraveManager {
    public record Grave(UUID id, UUID owner, String ownerName, Location location, List<ItemStack> items, int xp,
                        long createdAt, UUID marker, UUID hologram, List<String> original) {
        public Grave(UUID id, UUID owner, String ownerName, Location location, List<ItemStack> items, int xp,
                     long createdAt, UUID marker, UUID hologram) {
            this(id, owner, ownerName, location, items, xp, createdAt, marker, hologram, List.of());
        }

        public boolean occupies(Location block) {
            if (original.isEmpty() || block.getWorld() == null || !block.getWorld().equals(location.getWorld())) {
                return false;
            }
            int dy = block.getBlockY() - location.getBlockY();
            return block.getBlockX() == location.getBlockX() && block.getBlockZ() == location.getBlockZ()
                    && dy >= 0 && dy < original.size();
        }
    }

    private final java.util.Map<UUID, Long> teleportCooldowns = new java.util.concurrent.ConcurrentHashMap<>();

    private final ZellysGuard plugin;
    private final File fileOverride;
    private final java.util.concurrent.Executor asyncRunner;
    private static final NamespacedKey KEY = new NamespacedKey("zellysguard", "grave");

    private final List<Grave> graves = new CopyOnWriteArrayList<>();
    private final AtomicReference<String> pendingWrite = new AtomicReference<>();
    private final AtomicBoolean writing = new AtomicBoolean();

    public GraveManager() {
        this(null);
    }

    public GraveManager(ZellysGuard plugin) {
        this.plugin = plugin;
        this.fileOverride = null;
        this.asyncRunner = null;
    }

    /** Test seam: a fixed data file and the runner that stands in for the async scheduler. */
    GraveManager(File dataFile, java.util.concurrent.Executor asyncRunner) {
        this.plugin = null;
        this.fileOverride = dataFile;
        this.asyncRunner = asyncRunner;
    }

    public ZellysGuard plugin() {
        return plugin;
    }

    public void createGrave(Player p, Location loc) {
        if (p != null) {
            if (plugin != null && plugin.worldProfileService() != null && loc != null && loc.getWorld() != null) {
                var opt = plugin.worldProfileService().getProfile(loc.getWorld().getName());
                WorldProfile profile = opt != null ? opt.orElse(null) : null;
                if (profile != null && profile.keepInventory()) {
                    return;
                }
            }
            createGrave(p.getUniqueId(), loc);
        }
    }

    public void createGrave(UUID playerId, Location loc) {
        create(playerId, null, loc, List.of(), 0);
    }

    public Grave create(UUID owner, String ownerName, Location loc, List<ItemStack> items, int xp) {
        Location at = loc.clone();
        if (at.getWorld() != null && at.getY() < at.getWorld().getMinHeight() + 1) {
            at.setY(at.getWorld().getMinHeight() + 1);
        }
        UUID id = UUID.randomUUID();
        UUID marker = null;
        UUID hologram = null;
        at = at.toBlockLocation();
        List<String> original = List.of();
        if (plugin != null && at.getWorld() != null) {
            original = placeBlocks(at, owner);
            NamespacedKey key = key();
            double top = Math.max(1, original.size());
            Interaction interaction = at.getWorld().spawn(at.clone().add(0.5, 0, 0.5), Interaction.class, entity -> {
                entity.setInteractionWidth(1f);
                entity.setInteractionHeight((float) top);
                entity.getPersistentDataContainer().set(key, PersistentDataType.STRING, id.toString());
            });
            marker = interaction == null ? null : interaction.getUniqueId();
            if (plugin.guardConfig() == null || plugin.guardConfig().graveHologram()) {
                String label = plugin.translator().get(TranslationKey.GRAVE_HOLOGRAM, ownerName == null ? "?" : ownerName);
                TextDisplay text = at.getWorld().spawn(at.clone().add(0.5, top + 0.4, 0.5), TextDisplay.class, entity -> {
                    entity.text(Component.text(label));
                    entity.setBillboard(Display.Billboard.CENTER);
                    entity.getPersistentDataContainer().set(key, PersistentDataType.STRING, id.toString());
                });
                hologram = text == null ? null : text.getUniqueId();
            }
        }
        Grave grave = new Grave(id, owner, ownerName, at, List.copyOf(items), Math.max(0, xp), System.currentTimeMillis(), marker, hologram, original);
        graves.add(grave);
        save();
        return grave;
    }

    List<String> placeBlocks(Location at, UUID owner) {
        var cfg = plugin.guardConfig();
        if (cfg != null && !cfg.gravesBool("block.enabled", true)) {
            return List.of();
        }
        org.bukkit.Material head = material(cfg == null ? "PLAYER_HEAD" : cfg.gravesString("block.material", "PLAYER_HEAD"), org.bukkit.Material.PLAYER_HEAD);
        String baseName = cfg == null ? "MOSSY_COBBLESTONE" : cfg.gravesString("block.base", "MOSSY_COBBLESTONE");
        org.bukkit.Material base = baseName == null || baseName.isBlank() ? null : material(baseName, null);
        List<org.bukkit.Material> stack = base == null ? List.of(head) : List.of(base, head);
        List<String> original = new ArrayList<>();
        for (int i = 0; i < stack.size(); i++) {
            org.bukkit.block.Block block = at.getBlock().getRelative(0, i, 0);
            original.add(block.getBlockData().getAsString());
            block.setType(stack.get(i), false);
            if (block.getState() instanceof org.bukkit.block.Skull skull) {
                Player online = Bukkit.getPlayer(owner);
                if (online != null) {
                    skull.setProfile(io.papermc.paper.datacomponent.item.ResolvableProfile.resolvableProfile(online.getPlayerProfile()));
                    skull.update(true, false);
                }
            }
        }
        return List.copyOf(original);
    }

    static org.bukkit.Material material(String name, org.bukkit.Material fallback) {
        org.bukkit.Material m = name == null ? null : org.bukkit.Material.matchMaterial(name.trim());
        return m != null && m.isBlock() ? m : fallback;
    }

    public Grave byBlock(Location block) {
        for (Grave grave : graves) {
            if (grave.occupies(block)) {
                return grave;
            }
        }
        return null;
    }

    public Grave byId(String raw) {
        for (Grave grave : graves) {
            if (grave.id().toString().equals(raw)) {
                return grave;
            }
        }
        return null;
    }

    public List<Grave> of(UUID owner) {
        return graves.stream().filter(g -> g.owner().equals(owner)).toList();
    }

    public static long remainingMillis(Grave grave, long now, int minutes) {
        return minutes <= 0 ? -1 : Math.max(0, grave.createdAt() + minutes * 60_000L - now);
    }

    public long cooldownLeft(UUID player, long now, int seconds) {
        Long last = teleportCooldowns.get(player);
        return last == null || seconds <= 0 ? 0 : Math.max(0, last + seconds * 1000L - now);
    }

    public void markTeleport(UUID player, long now) {
        teleportCooldowns.put(player, now);
    }

    public List<Location> getGraves(UUID playerId) {
        return graves.stream().filter(g -> g.owner().equals(playerId)).map(Grave::location).toList();
    }

    public Grave byEntity(UUID entityId) {
        for (Grave grave : graves) {
            if (entityId.equals(grave.marker()) || entityId.equals(grave.hologram())) {
                return grave;
            }
        }
        return null;
    }

    public boolean known(String graveId) {
        try {
            UUID id = UUID.fromString(graveId);
            return graves.stream().anyMatch(g -> g.id().equals(id));
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    public static boolean mayOpen(Grave grave, UUID viewer, boolean bypass) {
        return bypass || grave.owner().equals(viewer);
    }

    public static List<Grave> expired(Iterable<Grave> all, long now, int minutes) {
        List<Grave> result = new ArrayList<>();
        if (minutes <= 0) {
            return result;
        }
        for (Grave grave : all) {
            if (now - grave.createdAt() >= minutes * 60_000L) {
                result.add(grave);
            }
        }
        return result;
    }

    public List<Grave> all() {
        return List.copyOf(graves);
    }

    public void loot(Player player, Grave grave) {
        if (!graves.remove(grave)) {
            return;
        }
        despawn(grave);
        for (ItemStack overflow : player.getInventory().addItem(grave.items().toArray(ItemStack[]::new)).values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), overflow);
        }
        player.giveExp(grave.xp());
        save();
    }

    public void expire(Grave grave) {
        if (!graves.remove(grave)) {
            return;
        }
        Location at = grave.location();
        Runnable drop = () -> {
            despawn(grave);
            World world = at.getWorld();
            if (world != null) {
                grave.items().forEach(item -> world.dropItemNaturally(at, item));
                if (grave.xp() > 0) {
                    world.spawn(at, ExperienceOrb.class, orb -> orb.setExperience(grave.xp()));
                }
            }
        };
        if (plugin != null) {
            ThreadRouter.region(plugin, at, drop);
        }
        save();
    }

    public void sweep() {
        int minutes = plugin == null || plugin.guardConfig() == null ? 0 : plugin.guardConfig().graveExpirationMinutes();
        for (Grave grave : expired(graves, System.currentTimeMillis(), minutes)) {
            expire(grave);
        }
    }

    public void clear(UUID playerId) {
        for (Grave grave : of(playerId)) {
            if (graves.remove(grave) && plugin != null) {
                ThreadRouter.region(plugin, grave.location(), () -> despawn(grave));
            }
        }
        save();
    }

    private void despawn(Grave grave) {
        if (plugin == null) {
            return;
        }
        for (int i = 0; i < grave.original().size(); i++) {
            org.bukkit.block.Block block = grave.location().getBlock().getRelative(0, i, 0);
            try {
                block.setBlockData(Bukkit.createBlockData(grave.original().get(i)), false);
            } catch (IllegalArgumentException invalid) {
                block.setType(org.bukkit.Material.AIR, false);
            }
        }
        for (UUID entityId : new UUID[] {grave.marker(), grave.hologram()}) {
            Entity entity = entityId == null ? null : Bukkit.getEntity(entityId);
            if (entity != null) {
                entity.remove();
            }
        }
    }

    public NamespacedKey key() {
        return KEY;
    }

    private File file() {
        if (fileOverride != null) {
            return fileOverride;
        }
        return plugin == null || plugin.getDataFolder() == null ? null : dev.zellys.guard.config.ModuleLayout.dataFile(plugin.getDataFolder(), "graves", "graves.yml");
    }

    /** Serialises the graves now (cheap, on the calling thread) and writes the file on an async thread, coalescing bursts. */
    public void save() {
        String snapshot = snapshot();
        if (snapshot == null) {
            return;
        }
        pendingWrite.set(snapshot);
        if (asyncRunner == null && (plugin == null || !plugin.isEnabled())) {
            flush();
        } else if (writing.compareAndSet(false, true)) {
            if (asyncRunner != null) {
                asyncRunner.execute(this::drain);
            } else {
                ThreadRouter.async(plugin, this::drain);
            }
        }
    }

    /** Writes the current state before returning; used when the module is disabled. */
    public void saveNow() {
        String snapshot = snapshot();
        if (snapshot != null) {
            pendingWrite.set(snapshot);
            flush();
        }
    }

    private void drain() {
        try {
            flush();
        } finally {
            writing.set(false);
            if (pendingWrite.get() != null && writing.compareAndSet(false, true)) {
                drain();
            }
        }
    }

    private synchronized void flush() {
        File file = file();
        String text;
        while (file != null && (text = pendingWrite.getAndSet(null)) != null) {
            try {
                dev.zellys.guard.storage.Dirs.ensure(file.getParentFile());
                Path target = file.toPath();
                Path temp = target.resolveSibling(target.getFileName() + ".tmp");
                Files.writeString(temp, text, StandardCharsets.UTF_8);
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException failed) {
                java.util.logging.Logger.getLogger("ZellysGuard").log(Level.WARNING, ConsoleLines.of(plugin, TranslationKey.CONSOLE_SAVE_FAILED, file.getName(), failed.getMessage()), failed);
            }
        }
    }

    private synchronized String snapshot() {
        if (file() == null) {
            return null;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        for (Grave grave : graves) {
            if (grave.location().getWorld() == null) {
                continue;
            }
            ConfigurationSection section = yaml.createSection(grave.id().toString());
            section.set("owner", grave.owner().toString());
            section.set("name", grave.ownerName());
            section.set("world", grave.location().getWorld().getName());
            section.set("x", grave.location().getX());
            section.set("y", grave.location().getY());
            section.set("z", grave.location().getZ());
            section.set("xp", grave.xp());
            section.set("created", grave.createdAt());
            section.set("marker", grave.marker() == null ? null : grave.marker().toString());
            section.set("hologram", grave.hologram() == null ? null : grave.hologram().toString());
            section.set("items", grave.items());
            section.set("original", grave.original());
        }
        return yaml.saveToString();
    }

    public void load() {
        File file = file();
        if (file == null || !file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        for (String raw : yaml.getKeys(false)) {
            ConfigurationSection s = yaml.getConfigurationSection(raw);
            World world = s == null ? null : Bukkit.getWorld(String.valueOf(s.getString("world")));
            if (world == null) {
                continue;
            }
            List<ItemStack> items = new ArrayList<>();
            for (Object item : s.getList("items", List.of())) {
                if (item instanceof ItemStack stack) {
                    items.add(stack);
                }
            }
            try {
                UUID id = UUID.fromString(raw);
                graves.add(new Grave(id, UUID.fromString(String.valueOf(s.getString("owner"))), s.getString("name"),
                        new Location(world, s.getDouble("x"), s.getDouble("y"), s.getDouble("z")), List.copyOf(items),
                        s.getInt("xp"), s.getLong("created"), uuid(s.getString("marker")), uuid(s.getString("hologram")),
                        List.copyOf(s.getStringList("original"))));
            } catch (IllegalArgumentException corrupt) {
                plugin.getLogger().warning(ConsoleLines.of(plugin, TranslationKey.CONSOLE_GRAVE_CORRUPT, raw));
            }
        }
    }

    private static UUID uuid(String raw) {
        try {
            return raw == null ? null : UUID.fromString(raw);
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }
}
