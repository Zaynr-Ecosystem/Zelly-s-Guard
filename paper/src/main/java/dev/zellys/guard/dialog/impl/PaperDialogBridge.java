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
package dev.zellys.guard.dialog.impl;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.dialog.DialogActionGuard;
import dev.zellys.guard.dialog.DialogBodyEntry;
import dev.zellys.guard.dialog.DialogBridge;
import dev.zellys.guard.dialog.DialogButton;
import dev.zellys.guard.dialog.DialogChrome;
import dev.zellys.guard.dialog.DialogFormAction;
import dev.zellys.guard.dialog.DialogFormField;
import dev.zellys.guard.dialog.DialogFormValues;
import dev.zellys.guard.dialog.DialogIcons;
import dev.zellys.guard.dialog.DialogSelect;
import dev.zellys.guard.dialog.DialogSprites;
import dev.zellys.guard.dialog.DialogTextField;
import dev.zellys.guard.dialog.DialogWidth;
import dev.zellys.guard.thread.ThreadRouter;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.action.DialogActionCallback;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.body.ItemDialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import io.papermc.paper.registry.data.dialog.input.TextDialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class PaperDialogBridge implements DialogBridge {
    private static final ClickCallback.Options CLICK_OPTIONS =
        ClickCallback.Options.builder().uses(ClickCallback.UNLIMITED_USES).build();
    /** The vanilla Search button in front of a search screen. */
    static final String SEARCH_ID = "search_submit";

    private final ZellysGuard plugin;

    public PaperDialogBridge(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    @Override
    public void closeDialog(@NotNull Player player) {
        player.closeDialog();
    }

    @Override
    public void showNotice(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<Component> body,
        @Nullable DialogButton ok
    ) {
        ActionButton button = ok != null ? sized(player, List.of(ok), 1).get(0) : null;
        show(player, base(title, plainBodies(body), List.of(), true),
            button != null ? DialogType.notice(button) : DialogType.notice());
    }

    /** Confirmations are the only screens Escape does not close: the answer is a deliberate click. */
    @Override
    public void showConfirmation(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<Component> body,
        @NotNull DialogButton yes,
        @NotNull DialogButton no
    ) {
        List<ActionButton> pair = sized(player, List.of(yes, no), 2, yes);
        show(player, base(title, plainBodies(body), List.of(), false), DialogType.confirmation(pair.get(0), pair.get(1)));
    }

    @Override
    public void showMultiAction(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<Component> body,
        @NotNull List<DialogButton> actions
    ) {
        grid(player, title, plainBodies(body), DialogChrome.vanillaLayout(actions, null, 2, null, DialogWidth.fixedSize(plugin)));
    }

    @Override
    public void showMultiAction(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<DialogBodyEntry> body,
        @NotNull List<DialogButton> actions,
        @Nullable DialogButton exit,
        int columns
    ) {
        grid(player, title, toDialogBodies(body), DialogChrome.vanillaLayout(actions, exit, columns, null, DialogWidth.fixedSize(plugin)));
    }

    private void grid(Player player, Component title, List<DialogBody> bodies, DialogChrome.VanillaLayout layout) {
        List<ActionButton> grid = sized(player, layout.grid(), layout.columns());
        ActionButton bottom = layout.bottom() != null ? sized(player, List.of(layout.bottom()), 1).get(0) : null;
        if (noticeOnly(grid.size())) {
            // Paper rejects an empty button list (an empty player or item list): show the bottom button as the content.
            show(player, base(title, bodies, List.of(), true), bottom != null ? DialogType.notice(bottom) : DialogType.notice());
            return;
        }
        show(player, base(title, bodies, List.of(), true), DialogType.multiAction(grid, bottom, Math.max(1, layout.columns())));
    }

    @Override
    public void showValueInput(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<DialogBodyEntry> body,
        @NotNull DialogTextField field,
        @NotNull Consumer<String> onSubmit,
        @Nullable DialogButton back
    ) {
        TextDialogInput textInput = DialogInput.text(
            field.key(),
            field.width() > 0 ? field.width() : DialogTextField.DEFAULT_WIDTH,
            field.label(),
            true,
            field.initialValue(),
            field.maxLength() > 0 ? field.maxLength() : 32,
            field.lines() > 1 ? TextDialogInput.MultilineOptions.create(field.lines(), field.lines() * 10 + 8) : null
        );
        Component label = Component.text(field.confirmLabel());
        ActionButton confirm = submit(label, DialogWidth.single(label, maxRow()), "input:" + field.key(), (view, p) -> {
            String value = view.getText(field.key());
            return () -> onSubmit.accept(value != null ? value : field.initialValue());
        });
        ActionButton backAction = back != null ? sized(player, List.of(back), 1).get(0) : null;
        show(player, base(title, toDialogBodies(body), List.of(textInput), true),
            DialogType.multiAction(List.of(confirm), backAction, 1));
    }

    @Override
    public void showSearchDialog(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<DialogBodyEntry> body,
        @NotNull DialogTextField field,
        @NotNull List<DialogButton> actions,
        @Nullable DialogButton exit,
        int columns,
        @NotNull Consumer<String> onSearch
    ) {
        DialogButton search = new DialogButton(SEARCH_ID, Component.text(field.confirmLabel()), null, null);
        DialogChrome.VanillaLayout layout = DialogChrome.vanillaLayout(actions, exit, columns, search, DialogWidth.fixedSize(plugin));
        List<ActionButton> buttons = new ArrayList<>(sized(player, layout.grid(), layout.columns()));
        buttons.set(0, submit(buttonLabel(player, search), buttons.get(0).width(), "search:" + field.key(), (view, p) -> {
            String term = view.getText(field.key());
            return () -> onSearch.accept(term != null ? term : "");
        }));
        ActionButton bottom = layout.bottom() != null ? sized(player, List.of(layout.bottom()), 1).get(0) : null;
        TextDialogInput input = DialogInput.text(field.key(), field.label()).width(field.width())
            .initial(field.initialValue()).maxLength(field.maxLength()).build();
        show(player, base(title, toDialogBodies(body), List.of(input), true),
            DialogType.multiAction(buttons, bottom, Math.max(1, layout.columns())));
    }

    @Override
    public void showForm(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<DialogBodyEntry> body,
        @NotNull List<DialogFormField> fields,
        @NotNull Component submitLabel,
        @NotNull Consumer<DialogFormValues> onSubmit,
        @Nullable DialogButton back
    ) {
        Component label = whitenLabel(submitLabel);
        ActionButton save = submit(label, DialogWidth.single(label, maxRow()), "form:save", (view, p) -> {
            DialogFormValues values = DialogFormValues.fromPaper(fields, view);
            return () -> onSubmit.accept(values);
        });
        ActionButton backAction = back != null ? sized(player, List.of(back), 1).get(0) : null;
        show(player, base(title, toDialogBodies(body), fields.stream().map(PaperDialogBridge::toInput).toList(), true),
            DialogType.multiAction(List.of(save), backAction, 1));
    }

    private static @NotNull DialogInput toInput(@NotNull DialogFormField field) {
        return switch (field) {
            case DialogFormField.Text text -> DialogInput.text(text.key(), text.label())
                .width(DialogTextField.DEFAULT_WIDTH)
                .initial(text.initial())
                .maxLength(text.maxLength())
                .build();
            case DialogFormField.Toggle toggle -> DialogInput.bool(toggle.key(), toggle.label())
                .initial(toggle.initial())
                .build();
            case DialogFormField.Slider slider -> DialogInput.numberRange(slider.key(), slider.label(), slider.min(), slider.max())
                .width(DialogTextField.DEFAULT_WIDTH)
                .step(slider.step())
                .initial(slider.initial())
                .build();
            case DialogFormField.Dropdown dropdown -> DialogInput.singleOption(dropdown.key(), dropdown.label(),
                    dropdown.options().stream()
                        .map(option -> SingleOptionDialogInput.OptionEntry.create(option.id(), option.label(), option.id().equals(dropdown.initialId())))
                        .toList())
                .width(DialogTextField.DEFAULT_WIDTH)
                .build();
        };
    }

    /** A button that reads the inputs of the screen and runs what {@code read} returns, once per click. */
    private ActionButton submit(Component label, int width, String gate, BiFunction<DialogResponseView, Player, Runnable> read) {
        return ActionButton.builder(label)
            .width(width)
            .action(DialogAction.customClick((view, audience) -> {
                if (!(audience instanceof Player p)) return;
                DialogActionGuard.dispatchGuarded(plugin, p, gate, null, read.apply(view, p));
            }, CLICK_OPTIONS))
            .build();
    }

    private int maxRow() {
        return DialogWidth.maxRow(plugin);
    }

    private @NotNull List<ActionButton> sized(@NotNull Player player, @NotNull List<DialogButton> buttons, int columns) {
        return sized(player, buttons, columns, null);
    }

    /** One width for the whole grid: the configured one, wider when a label needs it. {@code once} runs a single time. */
    private @NotNull List<ActionButton> sized(@NotNull Player player, @NotNull List<DialogButton> buttons, int columns,
                                              @Nullable DialogButton once) {
        List<Component> labels = buttons.stream().map(button -> buttonLabel(player, button)).toList();
        int extra = labels.stream().anyMatch(DialogSprites::decorated) ? DialogSprites.WIDTH : 0;
        int width = DialogWidth.fixedSize(plugin) ? DialogWidth.fixed(columns, maxRow())
            : DialogWidth.uniform(labels, columns, maxRow(), DialogWidth.preferred(plugin), extra);
        List<ActionButton> out = new ArrayList<>(buttons.size());
        for (int i = 0; i < buttons.size(); i++) {
            DialogButton button = buttons.get(i);
            out.add(toActionButton(button, labels.get(i), width, button == once));
        }
        return out;
    }

    private @NotNull Component buttonLabel(@NotNull Player player, @NotNull DialogButton button) {
        if (DialogChrome.isInactive(button.id())) {
            return button.label().color(NamedTextColor.DARK_GRAY);
        }
        return DialogSprites.decorate(plugin, player, DialogIcons.of(button), whitenLabel(button.label()));
    }

    private @NotNull ActionButton toActionButton(@NotNull DialogButton button, @NotNull Component label, int width,
                                                 boolean once) {
        ActionButton.Builder builder = ActionButton.builder(label).width(width);
        if (DialogChrome.isInactive(button.id())) {
            // No action: the vanilla client draws the button inactive (grey).
            return builder.build();
        }
        if (button.tooltip() != null) {
            builder.tooltip(button.tooltip());
        }
        return builder.action(DialogAction.customClick(createActionCallback(button, once), CLICK_OPTIONS)).build();
    }

    public @NotNull DialogActionCallback createActionCallback(@NotNull DialogButton btn, boolean forceSingleExecution) {
        var handler = btn.onClick();
        boolean singleExecution = forceSingleExecution || DialogActionGuard.isDestructiveAction(btn.id());
        AtomicBoolean singleExecutionGate = singleExecution ? new AtomicBoolean(false) : null;
        return (view, audience) -> {
            if (!(audience instanceof Player player)) return;
            if (handler != null) {
                DialogActionGuard.dispatchGuarded(plugin, player, btn.id(), singleExecutionGate, () -> handler.handle(player));
            } else {
                ThreadRouter.owner(plugin, player, player::closeDialog);
            }
        };
    }

    private static Component whitenLabel(Component label) {
        TextColor color = label.color();
        if (!label.children().isEmpty() || color == null) {
            return label;
        }
        int rgb = color.value();
        boolean muted = rgb == 0x666666 || rgb == 0xAAAAAA;
        return muted ? label : label.color(NamedTextColor.WHITE);
    }

    private static DialogBase base(Component title, List<DialogBody> bodies, List<DialogInput> inputs, boolean escape) {
        return DialogBase.builder(title)
            .body(bodies)
            .inputs(inputs)
            .canCloseWithEscape(escape)
            .pause(false)
            .afterAction(DialogBase.DialogAfterAction.NONE)
            .build();
    }

    private static void show(Player player, DialogBase base, DialogType type) {
        player.showDialog(Dialog.create(builder -> builder.empty().base(base).type(type)));
    }

    private List<DialogBody> plainBodies(List<Component> lines) {
        int width = DialogWidth.body(plugin);
        return lines.stream().<DialogBody>map(line -> DialogBody.plainMessage(line, width)).toList();
    }

    private @NotNull List<DialogBody> toDialogBodies(@NotNull List<DialogBodyEntry> entries) {
        int width = DialogWidth.body(plugin);
        List<DialogBody> bodies = new ArrayList<>(entries.size());
        for (DialogBodyEntry entry : entries) {
            if (entry.icon() != null) {
                ItemDialogBody.Builder icon = DialogBody.item(ItemStack.of(entry.icon())).showTooltip(false);
                if (entry.text() != null) {
                    icon.description(DialogBody.plainMessage(entry.text(), width - 40));
                }
                bodies.add(icon.build());
            } else if (entry.text() != null) {
                bodies.add(DialogBody.plainMessage(entry.text(), width));
            } else if (entry.item() != null) {
                bodies.add(DialogBody.item(entry.item()).build());
            }
        }
        return bodies;
    }

    public static boolean noticeOnly(int actionCount) {
        return actionCount == 0;
    }

    @Override
    public void showSelectForm(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<DialogBodyEntry> body,
        @NotNull List<DialogSelect> selects,
        @NotNull List<DialogFormAction> actions,
        @Nullable DialogButton back
    ) {
        List<DialogInput> inputs = new ArrayList<>();
        for (DialogSelect select : selects) {
            List<SingleOptionDialogInput.OptionEntry> entries = new ArrayList<>();
            for (DialogSelect.Option option : select.options()) {
                entries.add(SingleOptionDialogInput.OptionEntry.create(option.id(), option.label(), option.id().equals(select.initial())));
            }
            inputs.add(DialogInput.singleOption(select.key(), DialogTextField.DEFAULT_WIDTH, entries, select.label(), true));
        }
        List<ActionButton> buttons = new ArrayList<>();
        for (DialogFormAction action : actions) {
            DialogAction click = DialogAction.customClick((view, audience) -> {
                if (!(audience instanceof Player p)) return;
                java.util.Map<String, String> values = new java.util.LinkedHashMap<>();
                for (DialogSelect select : selects) {
                    values.put(select.key(), select.valid(view.getText(select.key())));
                }
                DialogActionGuard.dispatchGuarded(plugin, p, "form:" + action.id(), null, () -> action.onSubmit().handle(p, values));
            }, CLICK_OPTIONS);
            ActionButton.Builder builder = ActionButton.builder(action.label()).action(click)
                .width(DialogWidth.single(action.label(), maxRow()));
            if (action.tooltip() != null) {
                builder.tooltip(action.tooltip());
            }
            buttons.add(builder.build());
        }
        ActionButton backAction = back != null ? sized(player, List.of(back), 1).get(0) : null;
        boolean empty = noticeOnly(buttons.size());
        show(player, base(title, toDialogBodies(body), empty ? List.of() : inputs, true), empty
            ? (backAction != null ? DialogType.notice(backAction) : DialogType.notice())
            : DialogType.multiAction(buttons, backAction, Math.min(2, Math.max(1, buttons.size()))));
    }
}
