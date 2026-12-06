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
package dev.zellys.guard.debug;

import dev.zellys.guard.text.Messages;
import dev.zellys.guard.BuildInfo;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.debug.DiagnosticResult;
import dev.zellys.guard.common.debug.DiagnosticSummary;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import org.bukkit.command.CommandSender;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class DebugSuite {
    private final ZellysGuard plugin;
    private final List<DiagnosticGroup> groups = new ArrayList<>();

    public DebugSuite(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    public void register(DiagnosticGroup group) {
        groups.add(group);
    }

    public List<String> groupIds() {
        return groups.stream().map(DiagnosticGroup::id).toList();
    }

    public void run(CommandSender sender, Optional<String> groupId) {
        Translator t = plugin.translator();
        List<DiagnosticResult> results = new ArrayList<>();
        boolean foundGroup = false;

        for (DiagnosticGroup g : groups) {
            if (groupId.isPresent() && !g.id().equalsIgnoreCase(groupId.get())) continue;
            foundGroup = true;
            try {
                results.addAll(g.run(plugin));
            } catch (Exception e) {
                results.add(DiagnosticResult.fail(g.id(), "crash", e.toString()));
            }
        }

        if (groupId.isPresent() && !foundGroup) {
            Messages.send(sender, t, TranslationKey.DEBUG_UNKNOWN_GROUP, groupId.get());
            return;
        }

        BuildInfo build = BuildInfo.load();
        String buildMsg = t.get(TranslationKey.BOOT_BUILD, build.version(), build.compiled(), build.published());
        sender.sendMessage(buildMsg);
        plugin.getLogger().info(buildMsg);

        for (DiagnosticResult r : results) {
            String msg = r.passed() 
                ? t.get(TranslationKey.DEBUG_PASS, r.group(), r.name()) 
                : (r.detail().isEmpty() 
                    ? t.get(TranslationKey.DEBUG_FAIL, r.group(), r.name()) 
                    : t.get(TranslationKey.DEBUG_FAIL, r.group(), r.name()) + ": " + r.detail());
            sender.sendMessage(msg);
            plugin.getLogger().info(msg);
        }

        DiagnosticSummary sum = DiagnosticSummary.of(results);
        String finalMsg = t.get(TranslationKey.DEBUG_FINISHED, sum.passed(), sum.failed(), sum.total());
        sender.sendMessage(finalMsg);
        plugin.getLogger().info(finalMsg);
    }
}
