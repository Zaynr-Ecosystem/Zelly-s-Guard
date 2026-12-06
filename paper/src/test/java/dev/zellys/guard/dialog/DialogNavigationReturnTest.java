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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

final class DialogNavigationReturnTest {
    private static Player player() {
        UUID id = UUID.randomUUID();
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[] {Player.class},
            (proxy, method, args) -> method.getName().equals("getUniqueId") ? id : null);
    }

    @Test
    void backReturnsToWhereTheScreenWasOpenedFrom() {
        Player player = player();
        List<String> opened = new ArrayList<>();
        DialogButton.DialogClickHandler back = DialogNavigation.returning("module:clans", p -> opened.add("config list"));

        back.handle(player);
        DialogNavigation.cameFrom(player, "module:clans", () -> opened.add("clan menu"));
        back.handle(player);
        DialogNavigation.returning("module:homes", p -> opened.add("config list")).handle(player);
        DialogNavigation.forget(player);
        back.handle(player);

        assertEquals(List.of("config list", "clan menu", "config list", "config list"), opened);
    }
}
