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

import dev.zellys.guard.text.Messages;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.config.EcosystemRecommended;
import dev.zellys.guard.config.EcosystemRecommended.CommandDispatcher;
import dev.zellys.guard.config.EcosystemRecommended.EcosystemPlugin;
import dev.zellys.guard.config.EcosystemRecommended.InstalledDetector;
import dev.zellys.guard.config.RecommendedService;
import dev.zellys.guard.setup.SetupNotice;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;

public class RecommendedCommand implements Subcommand {
    private static final String USAGE_APPLY = "/zg recommended <all|config|modules|<module>> [force]";
    private static final String USAGE_UNDO = "/zg recommended undo <all|config|modules|<module>>";

    private final ZellysGuard plugin;
    private final InstalledDetector detector;
    private final CommandDispatcher dispatcher;
    private final Runnable reloader;

    public RecommendedCommand(ZellysGuard plugin) {
        this(
                plugin,
                EcosystemRecommended::detectInstalled,
                Bukkit::dispatchCommand,
                plugin != null ? plugin::reloadAll : () -> {});
    }

    RecommendedCommand(
            ZellysGuard plugin,
            InstalledDetector detector,
            CommandDispatcher dispatcher,
            Runnable reloader) {
        this.plugin = plugin;
        this.detector = detector;
        this.dispatcher = dispatcher;
        this.reloader = reloader;
    }

    @Override
    public String name() {
        return "recommended";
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
        if (plugin.guardConfig() != null && plugin.guardConfig().adminTiersEnabled()
                && !Permissions.ADMIN_OWNER.has(sender, plugin)) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_NO_PERMISSION);
            return;
        }
        if (args.length == 0) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_RECOMMENDED_USAGE, USAGE_APPLY);
            return;
        }
        boolean undo = "undo".equalsIgnoreCase(args[0]);
        if (undo && args.length < 2) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_RECOMMENDED_USAGE, USAGE_UNDO);
            return;
        }
        int targetIdx = undo ? 1 : 0;
        String target = args[targetIdx].toLowerCase(Locale.ROOT);
        if ("exclude".equals(target)) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_RECOMMENDED_USAGE, undo ? USAGE_UNDO : USAGE_APPLY);
            return;
        }
        boolean force = false;
        for (int i = targetIdx + 1; i < args.length; i++) {
            if (!undo && "force".equalsIgnoreCase(args[i]) && !force) {
                force = true;
            } else {
                Messages.send(sender, plugin.translator(), TranslationKey.CMD_RECOMMENDED_USAGE, undo ? USAGE_UNDO : USAGE_APPLY);
                return;
            }
        }

        RecommendedService.Result result = undo
                ? RecommendedService.undo(plugin, target)
                : RecommendedService.apply(plugin, target, force);
        if (result == RecommendedService.Result.APPLIED || result == RecommendedService.Result.UNDONE) {
            reloader.run();
        }
        report(sender, target, result);
        SetupNotice.refresh(plugin);
        if (result == RecommendedService.Result.UNKNOWN_TARGET) {
            return;
        }

        if (EcosystemRecommended.isCascadeTarget(target) && !EcosystemRecommended.isExternalCascadeActive()) {
            Set<EcosystemPlugin> installed = detector.detect();
            List<String> siblings = new ArrayList<>();
            final boolean effectiveForce = force;
            EcosystemRecommended.runWithinCascade(() -> {
                for (EcosystemPlugin sibling : EcosystemPlugin.values()) {
                    if (sibling == EcosystemPlugin.GUARD || !installed.contains(sibling)) {
                        continue;
                    }
                    String cmdLine = EcosystemRecommended.buildSiblingCommand(sibling, undo, target, effectiveForce, installed);
                    CommandSender targetSender = EcosystemRecommended.effectiveSenderFor(sibling, sender);
                    dispatcher.dispatch(targetSender, cmdLine);
                    siblings.add(sibling.id());
                }
            });
            if (!siblings.isEmpty()) {
                Messages.send(sender, plugin.translator(), TranslationKey.CMD_RECOMMENDED_CASCADE,
                        undo ? "undo " + target : target,
                        String.join(", ", siblings));
            }
        }
    }

    private void report(CommandSender sender, String target, RecommendedService.Result result) {
        TranslationKey key = switch (result) {
            case APPLIED -> TranslationKey.CMD_RECOMMENDED_APPLIED;
            case ALREADY -> TranslationKey.CMD_RECOMMENDED_ALREADY;
            case UNDONE -> TranslationKey.CMD_RECOMMENDED_UNDONE;
            case NOTHING_TO_UNDO -> TranslationKey.CMD_RECOMMENDED_NOTHING;
            case UNKNOWN_TARGET -> TranslationKey.CMD_RECOMMENDED_UNKNOWN;
            case FAILED -> TranslationKey.CMD_RECOMMENDED_FAILED;
        };
        Messages.send(sender, plugin.translator(), key, target);
        if (result == RecommendedService.Result.APPLIED || result == RecommendedService.Result.UNDONE) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_RECOMMENDED_RESTART);
        }
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        return EcosystemRecommended.complete(args, RecommendedService.targets());
    }
}
