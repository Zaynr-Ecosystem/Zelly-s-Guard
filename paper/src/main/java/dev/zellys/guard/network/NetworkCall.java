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
package dev.zellys.guard.network;

import dev.zellys.guard.ZellysGuard;
import org.jetbrains.annotations.NotNull;

/**
 * Every outgoing network call Guard makes, with the key that turns it off. A source scan
 * ({@code NetworkCallScanTest}) fails when code opens a connection that is not listed here, so this list
 * is what {@code legal/PRIVACY.md} and the wiki promise.
 */
public enum NetworkCall {
    /** Release check against the public GitHub tag list, at start and on the configured interval. */
    UPDATER("updater", "api.github.com", "network.update_checks", true),
    /** Anonymous usage statistics (bStats), started once with the server. */
    METRICS("metrics", "bstats.org", "network.metrics_enabled", false),
    /** Remote MySQL or MariaDB database, only while the storage type is mysql. */
    DATABASE("database", "storage.mysql.host", "storage.type", true),
    /** Paper library loader: downloads the database drivers once, then reuses its cache. */
    LIBRARIES("libraries", "repo.maven.apache.org", null, false);

    private final String id;
    private final String host;
    private final String configKey;
    private final boolean liveSwitch;

    NetworkCall(String id, String host, String configKey, boolean liveSwitch) {
        this.id = id;
        this.host = host;
        this.configKey = configKey;
        this.liveSwitch = liveSwitch;
    }

    public @NotNull String id() {
        return id;
    }

    /** Host name as published in the privacy file; for the database it is the key that holds the host. */
    public @NotNull String host() {
        return host;
    }

    /** The key that turns the call off, or null when the call cannot be switched. */
    public String configKey() {
        return configKey;
    }

    /** False when the switch only takes effect after a restart. */
    public boolean liveSwitch() {
        return liveSwitch;
    }

    /** The host this server really contacts. */
    public @NotNull String activeHost(@NotNull ZellysGuard plugin) {
        if (this == DATABASE) {
            Object configured = plugin.guardConfig().database().get("storage.mysql.host");
            return configured == null ? host : configured.toString();
        }
        return host;
    }

    public boolean enabled(@NotNull ZellysGuard plugin) {
        return switch (this) {
            case UPDATER -> plugin.guardConfig().flagAt("network.update_checks", true) && plugin.guardConfig().module("updater");
            case METRICS -> plugin.guardConfig().flagAt("network.metrics_enabled", true);
            case DATABASE -> "mysql".equalsIgnoreCase(plugin.guardConfig().storageType());
            case LIBRARIES -> true;
        };
    }
}
