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
package dev.zellys.guard.command;

import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.dialog.DialogOrigin;
import dev.zellys.guard.dialog.MessageDeliveryDialog;
import dev.zellys.guard.text.Delivery;
import dev.zellys.guard.text.DeliverySettings;
import dev.zellys.guard.text.Messages;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class MessagesCommand implements Subcommand {
    private static final String CONFIRM = "-y";
    private final ZellysGuard plugin;

    public MessagesCommand(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    @Override
    public String name() {
        return "messages";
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
        if (!Permissions.ADMIN.has(sender, plugin)) {
            send(sender, TranslationKey.CMD_NO_PERMISSION);
            return;
        }
        if (args.length > 0 && !args[0].equalsIgnoreCase("delivery")) {
            usage(sender);
            return;
        }
        if (args.length < 2) {
            if (sender instanceof Player player) {
                MessageDeliveryDialog.show(plugin, player, DialogOrigin.NONE);
            } else {
                for (Delivery.Kind kind : Delivery.Kind.values()) {
                    show(sender, kind.id(), DeliverySettings.channel(kind));
                }
                usage(sender);
            }
            return;
        }
        String target = args[1].toLowerCase(Locale.ROOT);
        switch (target) {
            case "all-chat" -> {
                if (confirmed(sender, args, target)) {
                    DeliverySettings.allToChat(plugin);
                    send(sender, TranslationKey.DELIVERY_ALL_CHAT);
                }
            }
            case "reset" -> {
                if (confirmed(sender, args, target)) {
                    DeliverySettings.resetOverrides(plugin);
                    send(sender, TranslationKey.DELIVERY_RESET);
                }
            }
            case "recommended" -> {
                DeliverySettings.recommended(plugin);
                send(sender, TranslationKey.DELIVERY_RECOMMENDED);
            }
            case "throttle" -> number(sender, args, 2, ms -> {
                DeliverySettings.setThrottleMs(plugin, ms);
                show(sender, target, DeliverySettings.throttleMs());
            });
            case "title" -> title(sender, args);
            default -> channel(sender, target, args.length > 2 ? args[2] : null);
        }
    }

    private void title(CommandSender sender, String[] args) {
        for (DeliverySettings.TitlePart part : DeliverySettings.TitlePart.values()) {
            if (args.length > 2 && part.id().equalsIgnoreCase(args[2])) {
                number(sender, args, 3, ticks -> {
                    DeliverySettings.setTicks(plugin, part, ticks);
                    show(sender, part.id(), DeliverySettings.ticks(part));
                });
                return;
            }
        }
        usage(sender);
    }

    private void channel(CommandSender sender, String target, String value) {
        Delivery.Kind kind = Delivery.Kind.parse(target);
        TranslationKey message = kind == null ? Delivery.byId(target) : null;
        if (kind == null && message == null) {
            send(sender, TranslationKey.DELIVERY_UNKNOWN, target);
            return;
        }
        if (value == null) {
            show(sender, target, kind != null ? DeliverySettings.channel(kind) : DeliverySettings.effective(message));
            return;
        }
        Delivery.Channel channel = Delivery.Channel.parse(value);
        boolean useDefault = value.equalsIgnoreCase("default");
        if (channel == null && !useDefault) {
            usage(sender);
            return;
        }
        if (kind != null) {
            DeliverySettings.setKind(plugin, kind, useDefault ? kind.recommended() : channel);
            show(sender, kind.id(), DeliverySettings.channel(kind));
        } else {
            DeliverySettings.setOverride(plugin, message, channel);
            show(sender, message.key(), DeliverySettings.effective(message));
        }
    }

    private boolean confirmed(CommandSender sender, String[] args, String action) {
        if (args.length > 2 && args[2].equalsIgnoreCase(CONFIRM)) {
            return true;
        }
        send(sender, TranslationKey.DELIVERY_CONFIRM, "/zg messages delivery " + action + " " + CONFIRM);
        return false;
    }

    private void number(CommandSender sender, String[] args, int index, java.util.function.IntConsumer apply) {
        if (args.length > index && args[index].matches("\\d{1,6}")) {
            apply.accept(Integer.parseInt(args[index]));
        } else {
            usage(sender);
        }
    }

    private void show(CommandSender sender, String name, Object value) {
        String shown = value instanceof Delivery.Channel channel
                ? plugin.translator().get(MessageDeliveryDialog.channelName(channel)) : String.valueOf(value);
        send(sender, TranslationKey.DELIVERY_VALUE, name, shown);
    }

    private void usage(CommandSender sender) {
        send(sender, TranslationKey.DELIVERY_USAGE);
    }

    private void send(CommandSender sender, TranslationKey key, Object... args) {
        Messages.send(sender, plugin.translator(), key, args);
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        if (args.length <= 1) {
            return matching(List.of("delivery"), args.length == 0 ? "" : args[0]);
        }
        if (args.length == 2) {
            List<String> targets = new ArrayList<>(List.of("all-chat", "recommended", "reset", "throttle", "title"));
            Arrays.stream(Delivery.Kind.values()).forEach(kind -> targets.add(kind.id()));
            Delivery.catalogue().keySet().forEach(key -> targets.add(key.key()));
            return matching(targets, args[1]);
        }
        if (args.length == 3) {
            return switch (args[1].toLowerCase(Locale.ROOT)) {
                case "all-chat", "reset" -> matching(List.of(CONFIRM), args[2]);
                case "recommended", "throttle" -> List.of();
                case "title" -> matching(
                        Arrays.stream(DeliverySettings.TitlePart.values()).map(DeliverySettings.TitlePart::id).toList(), args[2]);
                default -> matching(List.of("chat", "actionbar", "title", "none", "default"), args[2]);
            };
        }
        return List.of();
    }

    private static List<String> matching(List<String> options, String typed) {
        String prefix = typed.toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.startsWith(prefix)).toList();
    }
}
