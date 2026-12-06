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
package dev.zellys.guard.stones;

import java.util.function.Consumer;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.plugin.RegisteredServiceProvider;

public final class StoneEconomy {
    private static final String SERVICE = "net.milkbowl.vault.economy.Economy";

    enum Charge {
        PAID,
        NO_MONEY,
        UNAVAILABLE
    }

    private StoneEconomy() {
    }

    private static RegisteredServiceProvider<?> registration(Server server) {
        for (Class<?> service : server.getServicesManager().getKnownServices()) {
            if (SERVICE.equals(service.getName())) {
                return server.getServicesManager().getRegistration(service);
            }
        }
        return null;
    }

    public static boolean present(Server server) {
        return registration(server) != null;
    }

    static Charge charge(Server server, OfflinePlayer player, double amount, Consumer<String> problem) {
        RegisteredServiceProvider<?> economy = registration(server);
        if (economy == null) {
            return Charge.UNAVAILABLE;
        }
        try {
            Class<?> type = economy.getService();
            Object provider = economy.getProvider();
            if (!(boolean) type.getMethod("has", OfflinePlayer.class, double.class).invoke(provider, player, amount)) {
                return Charge.NO_MONEY;
            }
            Object response = type.getMethod("withdrawPlayer", OfflinePlayer.class, double.class)
                    .invoke(provider, player, amount);
            return (boolean) response.getClass().getMethod("transactionSuccess").invoke(response)
                    ? Charge.PAID : Charge.NO_MONEY;
        } catch (ReflectiveOperationException failure) {
            problem.accept(failure.toString());
            return Charge.UNAVAILABLE;
        }
    }
}
