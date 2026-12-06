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
package dev.zellys.guard.common.storage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Comparator;
import java.util.List;

public record Migration(String module, int version, List<String> statements) {
    public static void apply(Connection connection, List<Migration> migrations) throws SQLException {
        try (Statement st = connection.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS guard_schema (module VARCHAR(64) PRIMARY KEY, version INT NOT NULL)");
        }
        boolean auto = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            for (Migration m : migrations.stream().sorted(Comparator.comparing(Migration::module).thenComparingInt(Migration::version)).toList()) {
                if (m.version() <= current(connection, m.module())) {
                    continue;
                }
                try (Statement st = connection.createStatement()) {
                    for (String sql : m.statements()) {
                        st.execute(sql);
                    }
                }
                try (PreparedStatement del = connection.prepareStatement("DELETE FROM guard_schema WHERE module = ?");
                     PreparedStatement ins = connection.prepareStatement("INSERT INTO guard_schema (module, version) VALUES (?, ?)")) {
                    del.setString(1, m.module());
                    del.executeUpdate();
                    ins.setString(1, m.module());
                    ins.setInt(2, m.version());
                    ins.executeUpdate();
                }
                connection.commit();
            }
        } catch (SQLException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(auto);
        }
    }

    private static int current(Connection connection, String module) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT version FROM guard_schema WHERE module = ?")) {
            ps.setString(1, module);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }
}