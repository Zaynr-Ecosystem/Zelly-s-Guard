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
package dev.zellys.guard.storage;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import dev.zellys.guard.common.storage.AsyncWriter;
import dev.zellys.guard.common.storage.Migration;
import dev.zellys.guard.common.storage.SqlTask;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.thread.ThreadRouter;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.bukkit.plugin.Plugin;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;

public final class Database {
    @FunctionalInterface
    public interface SqlFunction<T> {
        T apply(Connection connection) throws SQLException;
    }

    private final Plugin plugin;
    private final Map<String, Object> settings;
    private final Translator translator;
    private HikariDataSource pool;
    private AsyncWriter writer;
    private ScheduledTask drainTask;
    private String kind;

    public Database(Plugin plugin, Map<String, Object> settings, Translator translator) {
        this.plugin = plugin;
        this.settings = settings;
        this.translator = translator;
    }

    public void start(List<Migration> migrations) {
        kind = (String) settings.get("storage.type");
        HikariConfig hc = new HikariConfig();
        if ("sqlite".equals(kind)) {
            String file = (String) settings.get("storage.sqlite.file");
            hc.setJdbcUrl("jdbc:sqlite:" + plugin.getDataFolder().toPath().resolve(file.contains("/") ? file : "data/" + file));
            hc.setMaximumPoolSize(1);
            hc.setConnectionInitSql("PRAGMA journal_mode=WAL");
        } else {
            String host = (String) settings.get("storage.mysql.host");
            int port = (int) settings.get("storage.mysql.port");
            String db = (String) settings.get("storage.mysql.database");
            String user = (String) settings.get("storage.mysql.user");
            String pass = (String) settings.get("storage.mysql.password");
            int pSize = (int) settings.get("storage.mysql.pool_size");
            hc.setDriverClassName("org.mariadb.jdbc.Driver");
            hc.setJdbcUrl(serverUrl(host, port, db));
            hc.setUsername(user);
            hc.setPassword(pass);
            hc.setMaximumPoolSize(pSize);
        }

        // The pool announces itself at INFO; the one ordered boot block already says the database is up.
        org.apache.logging.log4j.core.config.Configurator.setLevel("com.zaxxer.hikari", org.apache.logging.log4j.Level.WARN);
        pool = new HikariDataSource(hc);
        try (Connection c = pool.getConnection()) {
            Migration.apply(c, migrations);
        } catch (SQLException e) {
            plugin.getLogger().severe(translator.get(TranslationKey.STORAGE_FAILED, e.getMessage()));
            pool.close();
            pool = null;
            plugin.getServer().getPluginManager().disablePlugin(plugin);
            return;
        }

        writer = new AsyncWriter(pool::getConnection, warn -> {
            plugin.getLogger().warning(translator.get(TranslationKey.STORAGE_RETRY, 5, warn));
        }, 5000);
        
        drainTask = ThreadRouter.asyncRepeating(plugin, 250, () -> writer.drainOnce());
    }

    static String serverUrl(String host, int port, String database) {
        return "jdbc:mariadb://" + host + ":" + port + "/" + database + "?sslMode=disable&allowPublicKeyRetrieval=true";
    }

    public void submit(SqlTask task) {
        if (writer != null) writer.submit(task);
    }

    public <T> CompletableFuture<T> query(SqlFunction<T> function) {
        return CompletableFuture.supplyAsync(() -> {
            try (Connection c = pool.getConnection()) {
                return function.apply(c);
            } catch (SQLException e) {
                throw new RuntimeException(e);
            }
        });
    }

    public Connection connection() throws SQLException {
        return pool.getConnection();
    }

    public String kind() {
        return kind;
    }

    public void stop() {
        if (drainTask != null) {
            drainTask.cancel();
            drainTask = null;
        }
        if (writer != null) {
            int left = writer.flush(Duration.ofSeconds(10));
            if (left > 0) {
                plugin.getLogger().severe(translator.get(TranslationKey.STORAGE_UNWRITTEN, left));
            }
            writer = null;
        }
        if (pool != null) {
            pool.close();
            pool = null;
        }
    }
}
