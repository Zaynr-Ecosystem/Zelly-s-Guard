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

import java.util.UUID;
import org.jetbrains.annotations.NotNull;

public record BedrockIdentity(
    @NotNull String gamertag,
    @NotNull String serverName,
    @NotNull UUID serverId,
    @NotNull String xuid,
    boolean linked
) {
}
