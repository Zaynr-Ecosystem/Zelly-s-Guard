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

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class DialogNavigation {
    private static final String BUTTON_ID = "back";

    private static final ThreadLocal<Boolean> EXTERNAL_ORIGIN = ThreadLocal.withInitial(() -> false);

    private static final Map<UUID, Map<String, Runnable>> CAME_FROM = new ConcurrentHashMap<>();

    private static final Map<UUID, DialogOrigin> ADMIN_ORIGIN = new ConcurrentHashMap<>();

    private DialogNavigation() {}

    /** Remembers whether the admin hub was opened from the user hub (Back) or on its own (Close). */
    public static void adminOpenedFrom(@NotNull Player player, @NotNull DialogOrigin origin) {
        ADMIN_ORIGIN.put(player.getUniqueId(), origin);
    }

    public static @NotNull DialogOrigin adminOrigin(@NotNull Player player) {
        return ADMIN_ORIGIN.getOrDefault(player.getUniqueId(), DialogOrigin.NONE);
    }

    /** Remembers where a screen was opened from, so its Back returns there instead of to its usual parent. */
    public static void cameFrom(@NotNull Player player, @NotNull String screen, @NotNull Runnable back) {
        CAME_FROM.computeIfAbsent(player.getUniqueId(), id -> new ConcurrentHashMap<>()).put(screen, back);
    }

    public static boolean hasCameFrom(@NotNull Player player, @NotNull String screen) {
        return CAME_FROM.getOrDefault(player.getUniqueId(), Map.of()).containsKey(screen);
    }

    /** Back handler of a screen that can be opened from more than one place. */
    public static @NotNull DialogButton.DialogClickHandler returning(@NotNull String screen, @NotNull DialogButton.DialogClickHandler usual) {
        return p -> {
            Runnable back = CAME_FROM.getOrDefault(p.getUniqueId(), Map.of()).get(screen);
            if (back != null) {
                back.run();
            } else {
                usual.handle(p);
            }
        };
    }

    /** A hub screen or a command starts a new path. */
    public static void forget(@NotNull Player player) {
        UUID id = player.getUniqueId();
        if (id != null) {
            CAME_FROM.remove(id);
        }
    }

    public static void externalOrigin(boolean present) {
        EXTERNAL_ORIGIN.set(present);
    }

    public static DialogButton backButton(
        @NotNull ZellysGuard plugin,
        @Nullable DialogOrigin origin,
        @Nullable DialogButton.DialogClickHandler onBack
    ) {
        return backButton(plugin, origin, onBack, null);
    }

    public static DialogButton backButton(
        @NotNull ZellysGuard plugin,
        @Nullable DialogOrigin origin,
        @Nullable DialogButton.DialogClickHandler onBack,
        @Nullable TranslationKey tooltipOverride
    ) {
        DialogOrigin safeOrigin = origin != null ? origin : DialogOrigin.NONE;
        Translator t = plugin.translator();
        boolean closes = safeOrigin == DialogOrigin.NONE && !EXTERNAL_ORIGIN.get();
        String labelStr = closes ? t.get(TranslationKey.DIALOG_CLOSE) : t.get(TranslationKey.DIALOG_BACK);
        Component label = Component.text(GuardDialogStyles.stripColor(labelStr), GuardDialogStyles.SOFT_GRAY);

        TranslationKey tipKey = tooltipOverride != null ? tooltipOverride : (closes ? TranslationKey.DIALOG_CLOSE : TranslationKey.DIALOG_RETURN_PREVIOUS);
        Component tip = Component.text(GuardDialogStyles.stripColor(t.get(tipKey)), GuardDialogStyles.DARK_GRAY);

        DialogButton.DialogClickHandler fallback = onBack != null ? onBack : p -> navigateBack(plugin, p, safeOrigin);
        // Top-level screen: Back/Close returns to the mod K screen or the other plugin when the chain came from there (B9).
        DialogButton.DialogClickHandler handler = safeOrigin == DialogOrigin.NONE
            ? p -> {
                if (!dev.zellys.guard.link.MenuOriginLink.returnTo(p)) {
                    fallback.handle(p);
                }
            }
            : fallback;
        return new DialogButton(BUTTON_ID, label, tip, handler);
    }

    public static void navigateBack(@NotNull ZellysGuard plugin, @NotNull Player player, @Nullable DialogOrigin origin) {
        DialogOrigin safeOrigin = origin != null ? origin : DialogOrigin.NONE;
        switch (safeOrigin) {
            case ADMIN_MENU -> AdminMenuDialog.showReturn(plugin, player);
            case ROOT_MENU, USER_MENU -> UserMenuDialog.show(plugin, player, DialogOrigin.NONE);
            case CONFIG -> ConfigEditorDialog.show(plugin, player, DialogOrigin.ADMIN_MENU);
            case REGIONS -> RegionMenuDialog.show(plugin, player, DialogOrigin.USER_MENU);
            case STONES -> StonesMenuDialog.show(plugin, player, DialogOrigin.USER_MENU);
            case GRAVES -> GravesMenuDialog.show(plugin, player, DialogOrigin.USER_MENU);
            case PVP, COMBAT -> CombatMenuDialog.show(plugin, player, DialogOrigin.USER_MENU);
            case ANTIXRAY -> AntiXrayMenuDialog.show(plugin, player, DialogOrigin.ADMIN_MENU);
            case BLACKLIST -> BlacklistMenuDialog.show(plugin, player, DialogOrigin.ADMIN_MENU);
            case LOGGING -> LoggingMenuDialog.show(plugin, player, DialogOrigin.ADMIN_MENU);
            case INTEGRATIONS -> IntegrationsMenuDialog.show(plugin, player, DialogOrigin.ADMIN_MENU);
            case CLAIMS -> ClaimMenuDialog.show(plugin, player, DialogOrigin.REGIONS);
            default -> {
                DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
                if (bridge != null) {
                    bridge.closeDialog(player);
                }
            }
        }
    }

    public static void confirm(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull Component title, @NotNull String question,
                               @NotNull DialogButton.DialogClickHandler yes, @NotNull DialogButton.DialogClickHandler no) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            return;
        }
        Translator t = plugin.translator();
        bridge.showConfirmation(player, title, java.util.List.of(Component.text(GuardDialogStyles.stripColor(question), GuardDialogStyles.SOFT_GRAY)),
            new DialogButton("confirm_yes", Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.CLAIM_MENU_CONFIRM_YES)), GuardDialogStyles.PASTEL_CORAL), null, yes),
            new DialogButton("confirm_no", Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.CLAIM_MENU_CONFIRM_NO)), GuardDialogStyles.PASTEL_MINT), null, no));
    }
}
