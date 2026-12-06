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

import java.util.List;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface DialogBridge {
    void closeDialog(@NotNull Player player);

    void showNotice(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<Component> body,
        @Nullable DialogButton ok
    );

    void showConfirmation(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<Component> body,
        @NotNull DialogButton yes,
        @NotNull DialogButton no
    );

    void showMultiAction(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<Component> body,
        @NotNull List<DialogButton> actions
    );

    void showMultiAction(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<DialogBodyEntry> body,
        @NotNull List<DialogButton> actions,
        @Nullable DialogButton exit,
        int columns
    );

    void showValueInput(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<DialogBodyEntry> body,
        @NotNull DialogTextField field,
        @NotNull Consumer<String> onSubmit,
        @Nullable DialogButton back
    );

    void showSearchDialog(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<DialogBodyEntry> body,
        @NotNull DialogTextField field,
        @NotNull List<DialogButton> actions,
        @Nullable DialogButton exit,
        int columns,
        @NotNull Consumer<String> onSearch
    );

    void showSelectForm(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<DialogBodyEntry> body,
        @NotNull List<DialogSelect> selects,
        @NotNull List<DialogFormAction> actions,
        @Nullable DialogButton back
    );

    /** A search screen whose renderer may filter {@code results} while the player types; the others submit the text. */
    default void showLiveSearch(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<DialogBodyEntry> body,
        @NotNull DialogTextField field,
        @NotNull List<DialogButton> actions,
        @NotNull List<LiveResult> results,
        @NotNull LiveSearchOptions options,
        @Nullable DialogButton exit,
        int columns,
        @NotNull Consumer<String> onSearch
    ) {
        showSearchDialog(player, title, body, field, actions, exit, columns, onSearch);
    }

    /** Several settings with one submit button. */
    default void showForm(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<DialogBodyEntry> body,
        @NotNull List<DialogFormField> fields,
        @NotNull Component submitLabel,
        @NotNull Consumer<DialogFormValues> onSubmit,
        @Nullable DialogButton back
    ) {
        throw new UnsupportedOperationException(getClass().getSimpleName() + " does not render forms");
    }
}
