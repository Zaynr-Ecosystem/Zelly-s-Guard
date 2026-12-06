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
package dev.zellys.guard.platform;

import java.util.Optional;
import org.bukkit.entity.Player;
import org.geysermc.cumulus.form.Form;
import org.geysermc.floodgate.api.FloodgateApi;
import org.geysermc.floodgate.api.player.FloodgatePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

final class FloodgateBedrockPlatform implements BedrockPlatform, BedrockFormSender {
    private volatile @Nullable FloodgateApi api;

    @Override
    public boolean available() {
        try {
            return api() != null;
        } catch (LinkageError | RuntimeException failure) {
            dev.zellys.guard.link.ApiDrift.record("FloodgateBedrockPlatform.available", failure);
            return false;
        }
    }

    @Override
    public boolean isBedrock(@NotNull Player player) {
        return floodgatePlayer(player) != null;
    }

    @Override
    public @NotNull Optional<BedrockIdentity> identity(@NotNull Player player) {
        FloodgatePlayer bedrock = floodgatePlayer(player);
        if (bedrock == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(new BedrockIdentity(
                bedrock.getUsername(),
                bedrock.getCorrectUsername(),
                bedrock.getCorrectUniqueId(),
                bedrock.getXuid(),
                bedrock.isLinked()
            ));
        } catch (LinkageError | RuntimeException failure) {
            dev.zellys.guard.link.ApiDrift.record("FloodgateBedrockPlatform.identity", failure);
            return Optional.empty();
        }
    }

    @Override
    public @NotNull String prefix() {
        try {
            FloodgateApi current = api();
            if (current == null) {
                return "";
            }
            String prefix = current.getPlayerPrefix();
            return prefix != null ? prefix : "";
        } catch (LinkageError | RuntimeException failure) {
            dev.zellys.guard.link.ApiDrift.record("FloodgateBedrockPlatform.prefix", failure);
            return "";
        }
    }

    @Override
    public boolean sendForm(@NotNull Player player, @NotNull Form form) {
        try {
            FloodgatePlayer bedrock = floodgatePlayer(player);
            return bedrock != null && bedrock.sendForm(form);
        } catch (LinkageError | RuntimeException failure) {
            dev.zellys.guard.link.ApiDrift.record("FloodgateBedrockPlatform.sendForm", failure);
            return false;
        }
    }

    @Override
    public boolean closeForm(@NotNull Player player) {
        try {
            FloodgatePlayer bedrock = floodgatePlayer(player);
            FloodgateApi current = api();
            return bedrock != null && current != null && current.closeForm(bedrock.getCorrectUniqueId());
        } catch (LinkageError | RuntimeException failure) {
            dev.zellys.guard.link.ApiDrift.record("FloodgateBedrockPlatform.closeForm", failure);
            return false;
        }
    }

    private @Nullable FloodgatePlayer floodgatePlayer(@NotNull Player player) {
        try {
            FloodgateApi current = api();
            return current != null ? current.getPlayer(player.getUniqueId()) : null;
        } catch (LinkageError | RuntimeException failure) {
            dev.zellys.guard.link.ApiDrift.record("FloodgateBedrockPlatform.floodgatePlayer", failure);
            return null;
        }
    }

    private @Nullable FloodgateApi api() {
        FloodgateApi current = api;
        if (current == null) {
            current = FloodgateApi.getInstance();
            api = current;
        }
        return current;
    }
}
