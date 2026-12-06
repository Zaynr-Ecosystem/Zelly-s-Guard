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
package dev.zellys.guard.dialog;

import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.text.Delivery;
import dev.zellys.guard.text.DeliverySettings;
import dev.zellys.guard.text.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

public final class MessageDeliveryDialog {

    private MessageDeliveryDialog() {
    }

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin origin) {
        DialogBridge bridge = bridge(plugin, player);
        if (bridge == null) {
            return;
        }
        Translator t = plugin.translator();
        Consumer<Player> again = p -> show(plugin, p, origin);
        List<DialogButton> actions = new ArrayList<>();
        actions.add(button(t, "delivery_all_chat", TranslationKey.MENU_DELIVERY_ALL_CHAT,
                TranslationKey.MENU_DELIVERY_ALL_CHAT_TIP, GuardDialogStyles.SOFT_BLUE,
                p -> confirm(plugin, p, TranslationKey.MENU_DELIVERY_ALL_CHAT, () -> DeliverySettings.allToChat(plugin), again)));
        actions.add(button(t, "delivery_recommended", TranslationKey.MENU_DELIVERY_RECOMMENDED,
                TranslationKey.MENU_DELIVERY_RECOMMENDED_TIP, GuardDialogStyles.PASTEL_MINT,
                guarded(plugin, p -> {
                    DeliverySettings.recommended(plugin);
                    again.accept(p);
                })));
        for (Delivery.Kind kind : Delivery.Kind.values()) {
            Delivery.Channel channel = DeliverySettings.channel(kind);
            actions.add(new DialogButton("delivery_kind_" + kind.id(),
                    labelled(t.get(kindName(kind)), t.get(channelName(channel)), channel),
                    text(t.get(kindDescription(kind)), GuardDialogStyles.DARK_GRAY),
                    guarded(plugin, p -> {
                        DeliverySettings.setKind(plugin, kind, next(channel));
                        again.accept(p);
                    })));
        }
        actions.add(button(t, "delivery_per_message", TranslationKey.MENU_DELIVERY_PER_MESSAGE,
                TranslationKey.MENU_DELIVERY_PER_MESSAGE_TIP, GuardDialogStyles.PASTEL_GOLD,
                p -> showGroups(plugin, p, 0, origin)));
        actions.add(number(plugin, "delivery_throttle", TranslationKey.MENU_DELIVERY_THROTTLE,
                TranslationKey.MENU_DELIVERY_THROTTLE_TIP, DeliverySettings.throttleMs(),
                value -> DeliverySettings.setThrottleMs(plugin, value), again));
        for (DeliverySettings.TitlePart part : DeliverySettings.TitlePart.values()) {
            actions.add(number(plugin, "delivery_" + part.id(), partName(part), TranslationKey.MENU_DELIVERY_TICKS_TIP,
                    DeliverySettings.ticks(part), value -> DeliverySettings.setTicks(plugin, part, value), again));
        }
        actions.add(button(t, "delivery_reset", TranslationKey.MENU_DELIVERY_RESET, TranslationKey.MENU_DELIVERY_RESET_TIP,
                GuardDialogStyles.PASTEL_CORAL,
                p -> confirm(plugin, p, TranslationKey.MENU_DELIVERY_RESET, () -> DeliverySettings.resetOverrides(plugin), again)));
        DialogButton exit = DialogNavigation.backButton(plugin, origin, p -> {
            if (origin == DialogOrigin.NONE) {
                bridge.closeDialog(p);
            } else {
                AdminMenuDialog.show(plugin, p, DialogOrigin.ROOT_MENU);
            }
        });
        bridge.showMultiAction(player, title(t.get(TranslationKey.MENU_DELIVERY_TITLE)),
                List.of(line(t.get(TranslationKey.MENU_DELIVERY_INTRO))),
                DialogChrome.grouped(actions, t,
                        DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_USE, "delivery_kind_*", "delivery_per_message"),
                        DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_SETUP, "delivery_throttle")), exit, 2);
    }

    private static void showGroups(ZellysGuard plugin, Player player, int page, DialogOrigin origin) {
        Translator t = plugin.translator();
        Map<String, List<TranslationKey>> groups = groups();
        List<DialogButton> rows = new ArrayList<>();
        groups.forEach((group, keys) -> rows.add(new DialogButton("delivery_group_" + group,
                text(groupName(t, group) + " (" + keys.size() + ")", GuardDialogStyles.SOFT_BLUE),
                text(t.get(TranslationKey.MENU_DELIVERY_GROUP_TIP, keys.size()), GuardDialogStyles.DARK_GRAY),
                p -> showMessages(plugin, p, group, 0, origin))));
        paged(plugin, player, t.get(TranslationKey.MENU_DELIVERY_PER_MESSAGE), rows, page,
                p -> show(plugin, p, origin), (p, to) -> showGroups(plugin, p, to, origin));
    }

    private static void showMessages(ZellysGuard plugin, Player player, String group, int page, DialogOrigin origin) {
        Translator t = plugin.translator();
        List<DialogButton> rows = new ArrayList<>();
        for (TranslationKey key : groups().getOrDefault(group, List.of())) {
            Delivery.Channel own = DeliverySettings.override(key);
            Delivery.Channel effective = DeliverySettings.effective(key);
            String sample = GuardDialogStyles.stripColor(t.get(key).replace("%s", "…").replace('\n', ' '));
            String source = t.get(own == null ? TranslationKey.MENU_DELIVERY_FROM_KIND : TranslationKey.MENU_DELIVERY_FROM_OVERRIDE);
            rows.add(new DialogButton("delivery_msg_" + key.key(),
                    labelled(sample.length() > 40 ? sample.substring(0, 39) + "…" : sample,
                            t.get(channelName(effective)) + " " + source, effective),
                    text(t.get(TranslationKey.MENU_DELIVERY_MESSAGE_TIP, sample, key.key(),
                            t.get(kindName(Delivery.kindOf(key)))), GuardDialogStyles.DARK_GRAY),
                    guarded(plugin, p -> {
                        DeliverySettings.setOverride(plugin, key, own == null ? Delivery.Channel.CHAT
                                : own == Delivery.Channel.NONE ? null : next(own));
                        showMessages(plugin, p, group, page, origin);
                    })));
        }
        paged(plugin, player, groupName(t, group), rows, page,
                p -> showGroups(plugin, p, 0, origin), (p, to) -> showMessages(plugin, p, group, to, origin));
    }

    private interface Pager {
        void open(Player player, int page);
    }

    private static void paged(ZellysGuard plugin, Player player, String heading, List<DialogButton> rows, int page,
            Consumer<Player> back, Pager pager) {
        DialogBridge bridge = bridge(plugin, player);
        if (bridge == null) {
            return;
        }
        Translator t = plugin.translator();
        int size = DialogChrome.perPage(DialogChrome.pageSize(plugin), 0);
        int pages = Math.max(1, (rows.size() + size - 1) / size);
        int shown = Math.clamp(page, 0, pages - 1);
        List<DialogButton> actions = new ArrayList<>(
                rows.subList(shown * size, Math.min(rows.size(), (shown + 1) * size)));
        actions.addAll(DialogChrome.paginationRow(plugin, shown, pages,
                p -> pager.open(p, shown - 1), p -> pager.open(p, shown + 1)));
        bridge.showMultiAction(player, title(heading),
                List.of(line(t.get(TranslationKey.MENU_DELIVERY_PAGE, shown + 1, pages))),
                actions,
                DialogNavigation.backButton(plugin, DialogOrigin.ADMIN_MENU,
                        shown > 0 ? p -> pager.open(p, shown - 1) : back::accept), 1);
    }

    private static Map<String, List<TranslationKey>> groups() {
        Map<String, List<TranslationKey>> groups = new TreeMap<>();
        for (TranslationKey key : Delivery.catalogue().keySet()) {
            groups.computeIfAbsent(key.key().split("\\.")[0], g -> new ArrayList<>()).add(key);
        }
        return groups;
    }

    private static String groupName(Translator t, String group) {
        return t.raw("delivery.group." + group);
    }

    private static void confirm(ZellysGuard plugin, Player player, TranslationKey heading, Runnable action,
            Consumer<Player> again) {
        DialogBridge bridge = bridge(plugin, player);
        if (bridge == null) {
            return;
        }
        Translator t = plugin.translator();
        bridge.showConfirmation(player, title(t.get(heading)),
                List.of(text(t.get(TranslationKey.MENU_DELIVERY_CONFIRM), GuardDialogStyles.SOFT_GRAY)),
                new DialogButton("confirm_yes", text(t.get(TranslationKey.CLAIM_MENU_CONFIRM_YES), GuardDialogStyles.PASTEL_CORAL), null,
                        guarded(plugin, p -> {
                            action.run();
                            again.accept(p);
                        })),
                new DialogButton("confirm_no", text(t.get(TranslationKey.CLAIM_MENU_CONFIRM_NO), GuardDialogStyles.SOFT_GRAY), null,
                        again::accept));
    }

    private static DialogButton number(ZellysGuard plugin, String id, TranslationKey label, TranslationKey tip, int current,
            IntConsumer save, Consumer<Player> again) {
        Translator t = plugin.translator();
        String name = t.get(label);
        return new DialogButton(id,
                text(name + ": ", GuardDialogStyles.SOFT_GRAY).append(text(String.valueOf(current), GuardDialogStyles.PASTEL_GOLD)),
                text(t.get(tip), GuardDialogStyles.DARK_GRAY),
                guarded(plugin, p -> {
                    DialogBridge bridge = bridge(plugin, p);
                    if (bridge == null) {
                        return;
                    }
                    DialogTextField field = new DialogTextField("delivery_number", Component.text(name),
                            String.valueOf(current), 6, 200,
                            GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_SAVE)));
                    bridge.showValueInput(p, title(name), List.of(line(t.get(tip))), field, entered -> {
                        if (!allowed(plugin, p)) {
                            return;
                        }
                        if (entered.strip().matches("\\d{1,6}")) {
                            save.accept(Integer.parseInt(entered.strip()));
                        } else {
                            Messages.send(p, t, TranslationKey.DELIVERY_NOT_A_NUMBER, entered);
                        }
                        again.accept(p);
                    }, DialogNavigation.backButton(plugin, DialogOrigin.ADMIN_MENU, again::accept));
                }));
    }

    public static TranslationKey channelName(Delivery.Channel channel) {
        return switch (channel) {
            case CHAT -> TranslationKey.DELIVERY_CHANNEL_CHAT;
            case ACTIONBAR -> TranslationKey.DELIVERY_CHANNEL_ACTIONBAR;
            case TITLE -> TranslationKey.DELIVERY_CHANNEL_TITLE;
            case NONE -> TranslationKey.DELIVERY_CHANNEL_NONE;
        };
    }

    private static TranslationKey kindName(Delivery.Kind kind) {
        return switch (kind) {
            case DENIED -> TranslationKey.DELIVERY_KIND_DENIED_NAME;
            case NOTICE -> TranslationKey.DELIVERY_KIND_NOTICE_NAME;
            case COOLDOWN -> TranslationKey.DELIVERY_KIND_COOLDOWN_NAME;
            case RESULT -> TranslationKey.DELIVERY_KIND_RESULT_NAME;
            case ERROR -> TranslationKey.DELIVERY_KIND_ERROR_NAME;
            case INFO -> TranslationKey.DELIVERY_KIND_INFO_NAME;
        };
    }

    private static TranslationKey kindDescription(Delivery.Kind kind) {
        return switch (kind) {
            case DENIED -> TranslationKey.DELIVERY_KIND_DENIED_DESC;
            case NOTICE -> TranslationKey.DELIVERY_KIND_NOTICE_DESC;
            case COOLDOWN -> TranslationKey.DELIVERY_KIND_COOLDOWN_DESC;
            case RESULT -> TranslationKey.DELIVERY_KIND_RESULT_DESC;
            case ERROR -> TranslationKey.DELIVERY_KIND_ERROR_DESC;
            case INFO -> TranslationKey.DELIVERY_KIND_INFO_DESC;
        };
    }

    private static TranslationKey partName(DeliverySettings.TitlePart part) {
        return switch (part) {
            case FADE_IN -> TranslationKey.MENU_DELIVERY_FADE_IN;
            case STAY -> TranslationKey.MENU_DELIVERY_STAY;
            case FADE_OUT -> TranslationKey.MENU_DELIVERY_FADE_OUT;
        };
    }

    private static Delivery.Channel next(Delivery.Channel channel) {
        Delivery.Channel[] all = Delivery.Channel.values();
        return all[(channel.ordinal() + 1) % all.length];
    }

    private static Component labelled(String name, String value, Delivery.Channel channel) {
        TextColor color = channel == Delivery.Channel.NONE ? GuardDialogStyles.PASTEL_CORAL
                : channel == Delivery.Channel.CHAT ? GuardDialogStyles.PASTEL_MINT : GuardDialogStyles.PASTEL_GOLD;
        return text(name + ": ", GuardDialogStyles.SOFT_GRAY).append(text(value, color));
    }

    private static DialogBridge bridge(ZellysGuard plugin, Player player) {
        if (!allowed(plugin, player)) {
            return null;
        }
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            DialogUnavailable.notify(plugin, player);
        }
        return bridge;
    }

    private static boolean allowed(ZellysGuard plugin, Player player) {
        if (Permissions.ADMIN.has(player, plugin)) {
            return true;
        }
        Messages.send(player, plugin.translator(), TranslationKey.CMD_NO_PERMISSION);
        return false;
    }

    private static DialogButton.DialogClickHandler guarded(ZellysGuard plugin, Consumer<Player> action) {
        return p -> {
            if (allowed(plugin, p)) {
                action.accept(p);
            }
        };
    }

    private static DialogButton button(Translator t, String id, TranslationKey label, TranslationKey tip, TextColor color,
            DialogButton.DialogClickHandler action) {
        return new DialogButton(id, text(t.get(label), color), text(t.get(tip), GuardDialogStyles.DARK_GRAY), action);
    }

    private static Component text(String value, TextColor color) {
        return Component.text(GuardDialogStyles.stripColor(value), color);
    }

    private static Component title(String value) {
        return text(value, GuardDialogStyles.PASTEL_GOLD).decorate(TextDecoration.BOLD);
    }

    private static DialogBodyEntry line(String value) {
        return DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(value), GuardDialogStyles.SOFT_GRAY));
    }
}
