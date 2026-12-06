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
package dev.zellys.guard.link;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.claim.ClaimInfo;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.config.GuardConfig;
import dev.zellys.guard.region.Cuboid;
import dev.zellys.guard.region.Polygon;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionListener;
import dev.zellys.guard.region.RegionManager;
import dev.zellys.guard.region.RegionShape;
import dev.zellys.guard.region.TrustLevel;
import dev.zellys.guard.text.Messages;
import dev.zellys.guard.thread.ThreadRouter;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.DoubleSummaryStatistics;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.logging.Level;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.BoundingBox;

public final class ClaimLockBridge implements Listener {
    public interface Locks {
        CompletableFuture<List<Entry>> area(String world, BoundingBox box);

        UUID owner(Block block);

        String name(Block block);

        boolean transfer(Block block, UUID from, UUID to);

        boolean unlock(Block block);

        boolean open(Player player, Block block);

        boolean lockable(Block block);

        boolean lockableEntity(Material type, World world);
    }

    public record Entry(Location location, UUID owner) {
    }

    public record Moved(int done, int queued) {
    }

    public enum MenuRule { PASS, GRANT_MANAGER, DENY }

    private record Snapshot(long read, long at, List<Entry> entries) {
    }

    private static volatile ClaimLockBridge active;

    private final RegionManager regions;
    private final Locks locks;
    private final PendingLockQueue queue;
    private final Supplier<GuardConfig> config;
    private final BiConsumer<Location, Runnable> now;
    private final BiConsumer<Location, Runnable> later;
    private final Executor sync;
    private final Consumer<Throwable> failed;
    private final Map<UUID, Snapshot> cache = new ConcurrentHashMap<>();
    private final Set<UUID> loading = ConcurrentHashMap.newKeySet();
    private final AtomicLong reads = new AtomicLong();
    private Runnable shutdown = () -> { };

    ClaimLockBridge(RegionManager regions, Locks locks, PendingLockQueue queue, Supplier<GuardConfig> config,
                    BiConsumer<Location, Runnable> now, BiConsumer<Location, Runnable> later, Executor sync,
                    Consumer<Throwable> failed) {
        this.regions = regions;
        this.locks = locks;
        this.queue = queue;
        this.config = config;
        this.now = now;
        this.later = later;
        this.sync = sync;
        this.failed = failed;
    }

    public static void start(ZellysGuard plugin, RegionManager regions) {
        Plugin locksPlugin = BlockProtLink.of(plugin).resolve();
        if (locksPlugin == null || !locksPlugin.isEnabled()) {
            return;
        }
        if (!hasClaimApi(locksPlugin.getClass().getClassLoader())) {
            plugin.getLogger().info(plugin.translator().get(TranslationKey.CLAIM_LOCKS_API_OLD));
            return;
        }
        PendingLockQueue queue = new PendingLockQueue(dev.zellys.guard.config.ModuleLayout.dataFile(plugin.getDataFolder(), "claims", "pending-lock-transfers.yml"),
                broken -> plugin.getLogger().warning(plugin.translator().get(TranslationKey.CLAIM_LOCKS_QUEUE_BROKEN, broken)));
        BiConsumer<Location, Runnable> later = (location, task) -> plugin.getServer().getRegionScheduler()
                .runDelayed(plugin, location, scheduled -> task.run(), 1L);
        BlockProtAdapter adapter = new BlockProtAdapter(plugin);
        ClaimLockBridge bridge = new ClaimLockBridge(regions, adapter, queue, plugin::guardConfig,
                (location, task) -> ThreadRouter.region(plugin, location, task), later,
                task -> ThreadRouter.global(plugin, task),
                broken -> plugin.getLogger().log(Level.WARNING,
                        plugin.translator().get(TranslationKey.CLAIM_LOCKS_UPDATE_FAILED), broken));
        adapter.register(bridge);
        plugin.getServer().getPluginManager().registerEvents(bridge, plugin);
        bridge.shutdown = adapter::unregister;
        active = bridge;
        bridge.drainLoaded(plugin.getServer()::getWorld);
    }

    public static void stop() {
        ClaimLockBridge bridge = active;
        active = null;
        if (bridge != null) {
            HandlerList.unregisterAll(bridge);
            bridge.shutdown.run();
        }
    }

    public static void forget(ZellysGuard plugin, UUID player) {
        ClaimLockBridge bridge = active;
        PendingLockQueue queue = bridge != null ? bridge.queue
                : new PendingLockQueue(dev.zellys.guard.config.ModuleLayout.dataFile(plugin.getDataFolder(), "claims", "pending-lock-transfers.yml"),
                        broken -> plugin.getLogger().warning(plugin.translator().get(TranslationKey.CLAIM_LOCKS_QUEUE_BROKEN, broken)));
        queue.forget(player);
        if (bridge != null) {
            bridge.cache.remove(player);
        }
    }

    static boolean hasClaimApi(ClassLoader loader) {
        try {
            return hasClaimApi(Class.forName("de.sean.blockprot.bukkit.BlockProtAPI", false, loader));
        } catch (ClassNotFoundException | NoClassDefFoundError missing) {
            return false;
        }
    }

    static boolean hasClaimApi(Class<?> api) {
        return Arrays.stream(api.getMethods()).anyMatch(method -> "locksInArea".equals(method.getName()));
    }

    public static ClaimLockBridge active() {
        ClaimLockBridge bridge = active;
        return bridge != null && bridge.follows() ? bridge : null;
    }

    public static boolean lockable(Block block) {
        ClaimLockBridge bridge = active;
        return bridge != null && bridge.locks.lockable(block);
    }

    public static boolean lockableEntity(Material type, World world) {
        ClaimLockBridge bridge = active;
        return bridge != null && bridge.locks.lockableEntity(type, world);
    }

    public static void claimRemoved(Region claim) {
        ClaimLockBridge bridge = active();
        if (bridge != null && ClaimInfo.isClaim(claim)) {
            bridge.removed(claim);
        }
    }

    public static void claimTransferred(ZellysGuard plugin, Player actor, Region claim, Collection<UUID> from, UUID to) {
        ClaimLockBridge bridge = active();
        if (bridge != null) {
            bridge.report(bridge.transfer(claim, from, to), moved -> ThreadRouter.owner(plugin, actor, () -> Messages.send(actor, plugin.translator(), TranslationKey.CLAIM_LOCKS_TRANSFERRED, moved.done(), moved.queued())));
        }
    }

    boolean follows() {
        GuardConfig cfg = config.get();
        return cfg == null || cfg.claimsBool("block_locks.enabled", true);
    }

    public Locks locks() {
        return locks;
    }

    public Region claimAt(Location location) {
        Region best = null;
        for (Region region : regions.getRegionsAt(location)) {
            if (ClaimInfo.isClaim(region) && (best == null || region.priority() > best.priority())) {
                best = region;
            }
        }
        return best;
    }

    Region strangerRegion(Player player, Location location) {
        return RegionListener.protectedBlocksRegion(regions, player, location);
    }

    UUID bindTarget(UUID locker, Location location) {
        GuardConfig cfg = config.get();
        if (!follows() || cfg == null || !cfg.claimsBool("block_locks.bind_member_locks", false)) {
            return null;
        }
        return memberBindTarget(claimAt(location), locker);
    }

    UUID memberBindTarget(Region claim, UUID locker) {
        if (claim == null || claim.owners().isEmpty() || claim.owners().contains(locker)
                || !regions.allows(claim, locker, TrustLevel.BUILD)) {
            return null;
        }
        return claim.owners().iterator().next();
    }

    boolean grantsAccess(UUID player, Location location, UUID lockOwner, boolean container) {
        Region claim = follows() ? claimAt(location) : null;
        return claim != null && lockOwner != null && claim.owners().contains(lockOwner)
                && regions.allows(claim, player, container ? TrustLevel.CONTAINER : TrustLevel.ACCESS);
    }

    MenuRule menuRule(UUID player, Location location, UUID lockOwner, boolean admin) {
        Region claim = follows() ? claimAt(location) : null;
        if (claim == null || lockOwner == null || lockOwner.equals(player)) {
            return MenuRule.PASS;
        }
        if (regions.allows(claim, player, TrustLevel.MANAGE)) {
            return MenuRule.GRANT_MANAGER;
        }
        return admin ? MenuRule.PASS : MenuRule.DENY;
    }

    public CompletableFuture<List<Entry>> load(Region claim) {
        long read = reads.incrementAndGet();
        return locks.area(claim.shape().world().getName(), box(claim.shape())).thenApply(found -> {
            Snapshot fresh = new Snapshot(read, System.currentTimeMillis(),
                    found.stream().filter(entry -> claim.shape().contains(entry.location())).toList());
            return cache.merge(claim.id(), fresh, (old, next) -> next.read() > old.read() ? next : old).entries();
        });
    }

    static BoundingBox box(RegionShape shape) {
        if (shape instanceof Cuboid c) {
            return new BoundingBox(c.minX(), c.minY(), c.minZ(), c.maxX() + 1, c.maxY() + 1, c.maxZ() + 1);
        }
        Polygon polygon = (Polygon) shape;
        DoubleSummaryStatistics x = polygon.points().stream().mapToDouble(Location::getX).summaryStatistics();
        DoubleSummaryStatistics z = polygon.points().stream().mapToDouble(Location::getZ).summaryStatistics();
        return new BoundingBox(Math.floor(x.getMin()), polygon.minY(), Math.floor(z.getMin()),
                Math.floor(x.getMax()) + 1, polygon.maxY() + 1, Math.floor(z.getMax()) + 1);
    }

    public int count(Region claim) {
        GuardConfig cfg = config.get();
        long ttl = (cfg == null ? 30 : Math.max(0, cfg.claimsInt("block_locks.count_cache_seconds", 30))) * 1000L;
        Snapshot cached = cache.get(claim.id());
        if ((cached == null || System.currentTimeMillis() - cached.at() >= ttl) && loading.add(claim.id())) {
            report(load(claim).whenComplete((entries, error) -> loading.remove(claim.id())), entries -> { });
            cached = cache.get(claim.id());
        }
        return cached == null ? -1 : ownerLocks(claim, cached.entries()).size();
    }

    public String countText(Region claim) {
        int count = count(claim);
        return count < 0 ? "\u2026" : Integer.toString(count);
    }

    void changed(Location location) {
        for (Region region : regions.getRegionsAt(location)) {
            if (ClaimInfo.isClaim(region)) {
                report(load(region), entries -> { });
            }
        }
    }

    public List<Entry> ownerLocks(Region claim, List<Entry> inside) {
        return inside.stream().filter(entry -> claim.owners().contains(entry.owner())).toList();
    }

    public List<Entry> memberLocks(Region claim, List<Entry> inside) {
        return inside.stream().filter(entry -> claim.trust().containsKey(entry.owner())
                && !claim.owners().contains(entry.owner())).toList();
    }

    public List<Entry> strayLocks(Region claim, List<Entry> inside) {
        return inside.stream().filter(entry -> {
            Region inner = claimAt(entry.location());
            return !regions.allows(claim, entry.owner(), TrustLevel.ACCESS)
                    && (inner == null || !regions.allows(inner, entry.owner(), TrustLevel.ACCESS));
        }).toList();
    }

    public CompletableFuture<Moved> transfer(Region claim, Collection<UUID> from, UUID to) {
        return load(claim).thenApplyAsync(inside -> submit(claim.shape().world(), inside.stream()
                .filter(entry -> from.contains(entry.owner()))
                .map(entry -> PendingLockQueue.Job.at(entry.location(), entry.owner(), to)).toList()), sync);
    }

    public CompletableFuture<Moved> unlockStrays(Region claim) {
        return unlock(claim, inside -> strayLocks(claim, inside));
    }

    private CompletableFuture<Moved> unlock(Region claim, UnaryOperator<List<Entry>> pick) {
        return load(claim).thenApplyAsync(inside -> submit(claim.shape().world(), pick.apply(inside).stream()
                .map(entry -> PendingLockQueue.Job.at(entry.location(), entry.owner(), null)).toList()), sync);
    }

    void removed(Region claim) {
        GuardConfig cfg = config.get();
        if (cfg != null && "unlock".equalsIgnoreCase(cfg.claimsString("block_locks.on_abandon", "keep"))) {
            report(unlock(claim, inside -> ownerLocks(claim, inside)), moved -> cache.remove(claim.id()));
        } else {
            cache.remove(claim.id());
        }
    }

    private <T> void report(CompletableFuture<T> work, Consumer<T> then) {
        work.thenAccept(then).exceptionally(error -> {
            failed.accept(error);
            return null;
        });
    }

    private Moved submit(World world, List<PendingLockQueue.Job> jobs) {
        int done = 0;
        List<PendingLockQueue.Job> waiting = new ArrayList<>();
        for (PendingLockQueue.Job job : jobs) {
            if (!world.isChunkLoaded(job.x() >> 4, job.z() >> 4)) {
                if (queueing()) {
                    waiting.add(job);
                }
                continue;
            }
            Location location = new Location(world, job.x(), job.y(), job.z());
            now.accept(location, () -> {
                run(job, location.getBlock());
                changed(location);
            });
            done++;
        }
        queue.add(waiting);
        return new Moved(done, waiting.size());
    }

    private boolean queueing() {
        GuardConfig cfg = config.get();
        return cfg == null || cfg.claimsBool("block_locks.queue_unloaded", true);
    }

    private void run(PendingLockQueue.Job job, Block block) {
        if (job.to() != null) {
            locks.transfer(block, job.from(), job.to());
        } else if (job.from().equals(locks.owner(block))) {
            locks.unlock(block);
        }
    }

    void drain(World world, int chunkX, int chunkZ) {
        if (!queueing() || !world.isChunkLoaded(chunkX, chunkZ)) {
            return;
        }
        List<PendingLockQueue.Job> due = queue.in(world.getName(), chunkX, chunkZ);
        for (PendingLockQueue.Job job : due) {
            Block block = world.getBlockAt(job.x(), job.y(), job.z());
            run(job, block);
            changed(new Location(world, job.x(), job.y(), job.z()));
        }
        if (!due.isEmpty()) {
            queue.remove(due);
        }
    }

    private void drainLoaded(Function<String, World> worlds) {
        for (PendingLockQueue.Job job : queue.all()) {
            World world = worlds.apply(job.world());
            if (world != null && world.isChunkLoaded(job.x() >> 4, job.z() >> 4)) {
                later.accept(new Location(world, job.x(), job.y(), job.z()), () -> drain(world, job.x() >> 4, job.z() >> 4));
            }
        }
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        World world = event.getWorld();
        int x = event.getChunk().getX();
        int z = event.getChunk().getZ();
        if (!queue.in(world.getName(), x, z).isEmpty()) {
            later.accept(new Location(world, x << 4, 0, z << 4), () -> drain(world, x, z));
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        ClaimInfo.ownedBy(regions.all(), event.getPlayer().getUniqueId()).forEach(this::count);
    }
}
