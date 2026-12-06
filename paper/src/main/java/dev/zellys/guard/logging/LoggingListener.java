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
package dev.zellys.guard.logging;

import dev.zellys.guard.text.Messages;
import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.block.DoubleChest;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import dev.zellys.guard.config.GuardConfig;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.link.NexusLink;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

public class LoggingListener implements Listener {
    private final ZellysGuard plugin;
    private final LoggingModule module;
    private final ActionQueue queue;

    private final Map<java.util.UUID, Map<ItemStack, Integer>> snapshots = new java.util.concurrent.ConcurrentHashMap<>();

    public LoggingListener(ZellysGuard plugin, ActionQueue queue) {
        this(plugin, null, queue);
    }

    public LoggingListener(ZellysGuard plugin, LoggingModule module, ActionQueue queue) {
        this.plugin = plugin;
        this.module = module;
        this.queue = queue;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onInspectInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (action != Action.LEFT_CLICK_BLOCK && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (event.getHand() == EquipmentSlot.OFF_HAND) {
            return;
        }
        Block block = event.getClickedBlock();
        if (block == null) {
            return;
        }
        Player player = event.getPlayer();
        if (NexusLink.shouldSkipAuth(player)) {
            return;
        }
        LoggingModule active = resolveModule();
        if (active == null || !active.isInspecting(player.getUniqueId())) {
            return;
        }
        event.setCancelled(true);
        String worldName = block.getWorld() != null ? block.getWorld().getName() : "world";
        int bx = block.getX();
        int by = block.getY();
        int bz = block.getZ();
        active.runAsyncLookup(() -> {
            active.flush();
            List<LogDatabase.LogEntry> entries = active.database().lookupAt(worldName, bx, by, bz, 10);
            active.replyToSender(player, () -> {
                if (plugin != null && plugin.translator() != null) {
                    Messages.send(player, plugin.translator(), TranslationKey.LOG_EXECUTED);
                }
                for (LogDatabase.LogEntry entry : entries) {
                    player.sendMessage(Component.text(LoggingModule.formatEntry(entry)));
                }
            });
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (NexusLink.shouldSkipAuth(player)) {
            return;
        }
        LoggingModule active = resolveModule();
        if (active != null && active.isInspecting(player.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        Block block = event.getBlock();
        if (block == null || queue == null) {
            return;
        }
        String worldName = block.getWorld() != null ? block.getWorld().getName() : "world";
        Material type = block.getType();
        queue.push(new LogDatabase.LogEntry(
                worldName,
                block.getX(),
                block.getY(),
                block.getZ(),
                player.getUniqueId().toString(),
                player.getName(),
                "break",
                type != null ? type.name() : "AIR",
                block.getBlockData().getAsString(),
                System.currentTimeMillis()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (NexusLink.shouldSkipAuth(player)) {
            return;
        }
        LoggingModule active = resolveModule();
        if (active != null && active.isInspecting(player.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        Block block = event.getBlockPlaced();
        if (block == null || queue == null) {
            return;
        }
        String worldName = block.getWorld() != null ? block.getWorld().getName() : "world";
        Material type = block.getType();
        queue.push(new LogDatabase.LogEntry(
                worldName,
                block.getX(),
                block.getY(),
                block.getZ(),
                player.getUniqueId().toString(),
                player.getName(),
                "place",
                type != null ? type.name() : "AIR",
                block.getBlockData().getAsString(),
                System.currentTimeMillis()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onContainerOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player) || !logs("containers") || containerLocation(event.getInventory()) == null) {
            return;
        }
        snapshots.put(player.getUniqueId(), count(event.getInventory().getContents()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onContainerClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player) || queue == null) {
            return;
        }
        Map<ItemStack, Integer> before = snapshots.remove(player.getUniqueId());
        Location location = containerLocation(event.getInventory());
        if (before == null || location == null) {
            return;
        }
        Map<ItemStack, Integer> after = count(event.getInventory().getContents());
        Set<ItemStack> keys = new HashSet<>(before.keySet());
        keys.addAll(after.keySet());
        long now = System.currentTimeMillis();
        for (ItemStack key : keys) {
            int delta = after.getOrDefault(key, 0) - before.getOrDefault(key, 0);
            if (delta == 0) {
                continue;
            }
            queue.push(new LogDatabase.LogEntry(location.getWorld().getName(), location.getBlockX(), location.getBlockY(),
                    location.getBlockZ(), player.getUniqueId().toString(), player.getName(),
                    delta > 0 ? "container-add" : "container-remove", key.getType().name(),
                    RollbackEngine.encodeItem(key, Math.abs(delta)), now));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        if (!logs("chat")) {
            return;
        }
        logPlayer(event.getPlayer(), "chat", "-", PlainTextComponentSerializer.plainText().serialize(event.message()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        if (!logs("commands")) {
            return;
        }
        List<String> labels = plugin == null || plugin.guardConfig() == null
                ? GuardConfig.DEFAULT_COMMAND_REDACT : plugin.guardConfig().loggingCommandRedact();
        logPlayer(event.getPlayer(), "command", "-", redact(event.getMessage(), labels));
    }

    static String redact(String message, Collection<String> labels) {
        String[] parts = dev.zellys.guard.command.CommandLabels.split(message);
        int index = dev.zellys.guard.command.CommandLabels.match(parts, labels);
        if (index < 0 || parts.length <= index + 1) {
            return message;
        }
        return String.join(" ", Arrays.copyOfRange(parts, 0, index + 1)) + " <redacted>";
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onKill(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null || !logs("kills")) {
            return;
        }
        String victim = event.getEntity() instanceof Player dead ? dead.getName() : event.getEntity().getType().name();
        Location at = event.getEntity().getLocation();
        if (queue != null && at.getWorld() != null) {
            queue.push(new LogDatabase.LogEntry(at.getWorld().getName(), at.getBlockX(), at.getBlockY(), at.getBlockZ(),
                    killer.getUniqueId().toString(), killer.getName(), "kill", event.getEntity().getType().name(),
                    victim, System.currentTimeMillis()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSign(SignChangeEvent event) {
        if (!logs("signs") || queue == null) {
            return;
        }
        StringBuilder text = new StringBuilder();
        for (net.kyori.adventure.text.Component line : event.lines()) {
            if (!text.isEmpty()) {
                text.append(" | ");
            }
            text.append(line == null ? "" : PlainTextComponentSerializer.plainText().serialize(line));
        }
        Block block = event.getBlock();
        queue.push(new LogDatabase.LogEntry(block.getWorld().getName(), block.getX(), block.getY(), block.getZ(),
                event.getPlayer().getUniqueId().toString(), event.getPlayer().getName(), "sign", block.getType().name(),
                text.toString(), System.currentTimeMillis()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        if (logs("fire")) {
            logWorld(event.getBlock(), "#fire", "break");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        if (!logs("explosions")) {
            return;
        }
        String actor = "#" + event.getEntityType().name().toLowerCase(java.util.Locale.ROOT);
        for (Block block : event.blockList()) {
            logWorld(block, actor, "break");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        if (!logs("explosions")) {
            return;
        }
        for (Block block : event.blockList()) {
            logWorld(block, "#explosion", "break");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent event) {
        Block target = event.getToBlock();
        if (!logs("liquids") || target.getType().isAir() || target.isLiquid()) {
            return;
        }
        logWorld(target, event.getBlock().getType() == Material.LAVA ? "#lava" : "#water", "break");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMobChange(EntityChangeBlockEvent event) {
        Entity entity = event.getEntity();
        if (!logs("mobs") || entity instanceof Player || entity instanceof FallingBlock) {
            return;
        }
        String actor = "#" + entity.getType().name().toLowerCase(java.util.Locale.ROOT);
        Block block = event.getBlock();
        if (!block.getType().isAir()) {
            logWorld(block, actor, "break");
        } else if (!event.getTo().isAir()) {
            queue.push(new LogDatabase.LogEntry(block.getWorld().getName(), block.getX(), block.getY(), block.getZ(), "",
                    actor, "place", event.getTo().name(), event.getBlockData().getAsString(), System.currentTimeMillis()));
        }
    }

    private void logWorld(Block block, String actor, String action) {
        if (queue == null) {
            return;
        }
        queue.push(new LogDatabase.LogEntry(block.getWorld().getName(), block.getX(), block.getY(), block.getZ(), "",
                actor, action, block.getType().name(), block.getBlockData().getAsString(), System.currentTimeMillis()));
    }

    private void logPlayer(Player player, String action, String material, String details) {
        if (queue == null || NexusLink.shouldSkipAuth(player)) {
            return;
        }
        Location at = player.getLocation();
        queue.push(new LogDatabase.LogEntry(at.getWorld().getName(), at.getBlockX(), at.getBlockY(), at.getBlockZ(),
                player.getUniqueId().toString(), player.getName(), action, material, details, System.currentTimeMillis()));
    }

    private boolean logs(String kind) {
        return plugin == null || plugin.guardConfig() == null || plugin.guardConfig().loggingTracks(kind);
    }

    static Location containerLocation(Inventory inventory) {
        InventoryHolder holder = inventory.getHolder(false);
        if (holder instanceof Container container) {
            return container.getLocation();
        }
        if (holder instanceof DoubleChest chest && chest.getLeftSide(false) instanceof Container left) {
            return left.getLocation();
        }
        return null;
    }

    static Map<ItemStack, Integer> count(ItemStack[] contents) {
        Map<ItemStack, Integer> counts = new HashMap<>();
        for (ItemStack item : contents) {
            if (item != null && !item.getType().isAir()) {
                counts.merge(item.asOne(), item.getAmount(), Integer::sum);
            }
        }
        return counts;
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        if (event == null || event.getPlayer() == null) {
            return;
        }
        LoggingModule active = resolveModule();
        if (active != null) {
            active.setInspecting(event.getPlayer().getUniqueId(), false);
        }
    }

    private LoggingModule resolveModule() {
        if (module != null) {
            return module;
        }
        return plugin != null ? plugin.loggingModule() : null;
    }
}
