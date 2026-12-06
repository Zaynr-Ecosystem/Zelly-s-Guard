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

import dev.zellys.guard.text.Messages;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.command.Subcommand;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.dialog.DialogOrigin;
import dev.zellys.guard.menu.MenuOpener;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class StoneCommand implements Subcommand {
    public static final int MAX_GIVE = 640;

    private final ZellysGuard plugin;
    private final StoneManager manager;

    public StoneCommand(ZellysGuard plugin, StoneManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    @Override
    public String name() {
        return "stone";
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
        String action = args.length == 0 ? "menu" : args[0].toLowerCase(java.util.Locale.ROOT);
        switch (action) {
            case "menu" -> {
                if (sender instanceof Player player) {
                    MenuOpener.openStonesMenu(plugin, player, DialogOrigin.NONE);
                } else {
                    error(sender, TranslationKey.CMD_PLAYERS_ONLY);
                }
            }
            case "info" -> send(sender, TranslationKey.STONE_LIMIT_INFO, manager.maxPerPlayer());
            case "list" -> list(sender);
            case "give" -> give(sender, args);
            case "buy" -> buy(sender, args);
            case "tier" -> tier(sender, args);
            default -> error(sender, TranslationKey.CMD_UNKNOWN);
        }
    }

    private void list(CommandSender sender) {
        send(sender, TranslationKey.STONE_LIST_HEADER);
        for (StoneTier tier : manager.tiers().values()) {
            String price = tier.price() > 0 ? String.valueOf(tier.price()) : "-";
            send(sender, TranslationKey.STONE_LIST_ROW, tier.id(), StoneItems.label(plugin.translator(), tier),
                    tier.width(), tier.length(), price);
        }
    }

    private void give(CommandSender sender, String[] args) {
        if (!admin(sender)) {
            return;
        }
        if (args.length < 3) {
            error(sender, TranslationKey.STONE_USAGE_GIVE);
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            error(sender, TranslationKey.STONE_PLAYER_OFFLINE, args[1]);
            return;
        }
        Collection<StoneTier> wanted = "all".equalsIgnoreCase(args[2]) ? manager.tiers().values()
                : manager.tiers().containsKey(args[2]) ? List.of(manager.tiers().get(args[2])) : List.of();
        if (wanted.isEmpty()) {
            error(sender, TranslationKey.STONE_UNKNOWN_NAME, args[2]);
            return;
        }
        int amount = args.length > 3 ? amount(args[3]) : 1;
        if (amount < 0) {
            error(sender, TranslationKey.STONE_USAGE_GIVE);
            return;
        }
        for (StoneTier tier : wanted) {
            deliver(target, tier, amount);
            String label = StoneItems.label(plugin.translator(), tier);
            send(target, TranslationKey.STONE_RECEIVED, amount, label);
            if (!target.equals(sender)) {
                send(sender, TranslationKey.STONE_GIVEN, amount, label, target.getName());
            }
        }
    }

    static int amount(String text) {
        try {
            int value = Integer.parseInt(text);
            return value >= 1 && value <= MAX_GIVE ? value : -1;
        } catch (NumberFormatException invalid) {
            return -1;
        }
    }

    private void deliver(Player target, StoneTier tier, int amount) {
        ItemStack item = StoneItems.create(plugin.translator(), tier, 1);
        for (int left = amount; left > 0; left -= item.getMaxStackSize()) {
            ItemStack stack = item.clone();
            stack.setAmount(Math.min(left, item.getMaxStackSize()));
            target.getInventory().addItem(stack).values()
                    .forEach(rest -> target.getWorld().dropItemNaturally(target.getLocation(), rest));
        }
    }

    private void buy(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            error(sender, TranslationKey.CMD_PLAYERS_ONLY);
            return;
        }
        StoneTier tier = args.length > 1 ? manager.tiers().get(args[1]) : null;
        if (tier == null) {
            error(sender, TranslationKey.STONE_UNKNOWN_NAME, args.length > 1 ? args[1] : "-");
            return;
        }
        StoneEconomy.Charge charge = tier.price() > 0
                ? StoneEconomy.charge(plugin.getServer(), player, tier.price(), problem -> plugin.getLogger()
                        .warning(plugin.translator().get(TranslationKey.STONES_ECONOMY_FAILED, problem)))
                : StoneEconomy.Charge.UNAVAILABLE;
        switch (charge) {
            case PAID -> {
                deliver(player, tier, 1);
                send(player, TranslationKey.STONE_BUY_OK, StoneItems.label(plugin.translator(), tier), tier.price());
            }
            case NO_MONEY -> error(player, TranslationKey.STONE_BUY_NO_MONEY, tier.price());
            case UNAVAILABLE -> error(player, TranslationKey.STONE_BUY_DISABLED);
        }
    }

    private void tier(CommandSender sender, String[] args) {
        if (!admin(sender)) {
            return;
        }
        try {
            if (args.length >= 5 && "set".equalsIgnoreCase(args[1])) {
                String value = String.join(" ", Arrays.copyOfRange(args, 4, args.length));
                if ("name".equalsIgnoreCase(args[3]) || "lore".equalsIgnoreCase(args[3])) {
                    value = dev.zellys.guard.dialog.PiiGuard.screen(plugin, sender, value);
                    if (value == null) {
                        return;
                    }
                }
                TranslationKey problem = StoneConfig.set(StonesModule.file(plugin), args[2],
                        args[3].toLowerCase(java.util.Locale.ROOT), value, StoneItems::usable);
                if (problem != null) {
                    error(sender, problem, args[2]);
                    return;
                }
                manager.apply(StonesModule.load(plugin));
                send(sender, TranslationKey.STONE_EDIT_SAVED);
            } else if (args.length >= 3 && "delete".equalsIgnoreCase(args[1])) {
                if (args.length < 4 || !"confirm".equalsIgnoreCase(args[3])) {
                    send(sender, TranslationKey.STONE_DELETE_CONFIRM_HINT, args[2]);
                    return;
                }
                if (!StoneConfig.delete(StonesModule.file(plugin), args[2])) {
                    error(sender, TranslationKey.STONE_UNKNOWN_NAME, args[2]);
                    return;
                }
                manager.apply(StonesModule.load(plugin));
                send(sender, TranslationKey.STONE_DELETED);
            } else {
                error(sender, TranslationKey.STONE_USAGE_TIER);
            }
        } catch (IOException failure) {
            plugin.getLogger().warning(plugin.translator().get(TranslationKey.STONES_SAVE_FAILED, failure.getMessage()));
            error(sender, TranslationKey.STONE_EDIT_FAILED);
        }
    }

    private boolean admin(CommandSender sender) {
        if (Permissions.ADMIN.has(sender, plugin)) {
            return true;
        }
        error(sender, TranslationKey.CMD_NO_PERMISSION);
        return false;
    }

    private void send(CommandSender sender, TranslationKey key, Object... args) {
        Messages.send(sender, plugin.translator(), key, args);
    }

    private void error(CommandSender sender, TranslationKey key, Object... args) {
        Messages.send(sender, plugin.translator(), Messages.Tone.ERROR, key, args);
    }

    private Collection<String> ids() {
        return manager == null ? List.of() : manager.tiers().keySet();
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        boolean admin = Permissions.ADMIN.has(sender, plugin);
        List<String> options = new ArrayList<>();
        String action = args.length > 1 ? args[0].toLowerCase(java.util.Locale.ROOT) : "";
        if (args.length == 1) {
            options.addAll(List.of("info", "menu", "list", "buy"));
            if (admin) {
                options.addAll(List.of("give", "tier"));
            }
        } else if (args.length == 2 && "buy".equals(action)) {
            options.addAll(ids());
        } else if (admin && "give".equals(action)) {
            if (args.length == 2 && Bukkit.getServer() != null) {
                Bukkit.getOnlinePlayers().forEach(player -> options.add(player.getName()));
            } else if (args.length == 3) {
                options.add("all");
                options.addAll(ids());
            }
        } else if (admin && "tier".equals(action)) {
            if (args.length == 2) {
                options.addAll(List.of("set", "delete"));
            } else if (args.length == 3) {
                options.addAll(ids());
            } else if (args.length == 4) {
                options.addAll("set".equalsIgnoreCase(args[1]) ? StoneConfig.FIELDS : List.of("confirm"));
            }
        }
        String typed = args.length == 0 ? "" : args[args.length - 1].toLowerCase(java.util.Locale.ROOT);
        return options.stream().filter(option -> option.toLowerCase(java.util.Locale.ROOT).startsWith(typed)).toList();
    }
}
