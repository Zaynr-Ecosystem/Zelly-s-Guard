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
package dev.zellys.guard.boot;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.boot.BootLine;
import dev.zellys.guard.common.boot.BootPrinter;
import dev.zellys.guard.common.boot.BootReport;
import dev.zellys.guard.common.boot.NetworkTable;
import dev.zellys.guard.network.NetworkReport;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.ServerLoadEvent;

/**
 * Guard's part of the boot output. Guard always publishes its module lines and outgoing calls; the ecosystem block is
 * printed by Nexus when Nexus is enabled, and by Guard itself (with the other plugins' sections) when it is not.
 */
public final class GuardBoot implements Listener {
    private static final String NEXUS = "ZellysNexus";
    private final ZellysGuard plugin;
    private final BootReport report;

    public GuardBoot(ZellysGuard plugin, BootReport report) {
        this.plugin = plugin;
        this.report = report;
    }

    /** Publishes Guard's contribution and registers the listener that prints once the server has loaded. */
    public static void install(ZellysGuard plugin, BootReport report) {
        GuardBoot boot = new GuardBoot(plugin, report);
        EcosystemBoot.publish(plugin, boot::contribution);
        ReflectionCheck.run(plugin);
        plugin.getServer().getPluginManager().registerEvents(boot, plugin);
    }

    Map<String, List<String>> contribution() {
        return Map.of(
                EcosystemBoot.SECTION, BootPrinter.renderModules(report, plugin.translator()).stream().map(GuardBoot::toLegacy).toList(),
                EcosystemBoot.NETWORK, NetworkReport.rows(plugin).stream().map(NetworkTable.Row::encode).toList());
    }

    @EventHandler
    public void onServerLoad(ServerLoadEvent event) {
        if (event.getType() != ServerLoadEvent.LoadType.STARTUP || plugin.getServer().getPluginManager().isPluginEnabled(NEXUS)) {
            return;
        }
        Audience console = plugin.getServer().getConsoleSender();
        send(console, BootPrinter.render(report, plugin.translator()));
        List<NetworkTable.Row> rows = new ArrayList<>(NetworkReport.rows(plugin));
        EcosystemBoot.collect(plugin.getServer(), plugin).forEach((name, data) -> {
            if (!name.equals("ZellysGuard")) {
                data.getOrDefault(EcosystemBoot.SECTION, List.of()).forEach(line ->
                        console.sendMessage(LegacyComponentSerializer.legacySection().deserialize(line)));
                rows.addAll(NetworkTable.parse("BPR", data.getOrDefault(EcosystemBoot.NETWORK, List.of())));
            }
        });
        send(console, NetworkTable.render(rows, plugin.translator()));
        dev.zellys.guard.setup.SetupNotice.printBanner(plugin);
    }

    private static void send(Audience audience, List<BootLine> lines) {
        for (BootLine line : lines) {
            Component row = Component.empty();
            for (BootLine.Segment segment : line.segments()) {
                row = row.append(Component.text(segment.text(), TextColor.color(segment.color())));
            }
            audience.sendMessage(row);
        }
    }

    static String toLegacy(BootLine line) {
        StringBuilder out = new StringBuilder();
        for (BootLine.Segment segment : line.segments()) {
            out.append("§x");
            for (char digit : String.format("%06x", segment.color() & 0xFFFFFF).toCharArray()) {
                out.append('§').append(digit);
            }
            out.append(segment.text());
        }
        return out.toString();
    }
}
