// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.storage;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

public class DatabaseManager {
    private final Connection connection;

    public DatabaseManager(JavaPlugin plugin) throws Exception {
        File dataFolder = plugin.getDataFolder();

        if (!dataFolder.exists()) {
            dataFolder.mkdirs();
        }

        File dbFile = new File(dataFolder, "database.db");

        String jdbcUrl = "jdbc:sqlite:" + dbFile.getAbsolutePath();
        connection = DriverManager.getConnection(jdbcUrl);

        configureSQLite();
        createTables();
        migrate();
    }

    private void configureSQLite() throws Exception {
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("PRAGMA journal_mode=WAL;");
            stmt.execute("PRAGMA synchronous=NORMAL;");
            stmt.execute("PRAGMA foreign_keys=ON;");
        }
    }

    private void createTables() throws Exception {
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS urls (
                        hash TEXT PRIMARY KEY,
                        url TEXT NOT NULL,
                        status TEXT NOT NULL,
                        moderated_by TEXT,
                        created_at INTEGER NOT NULL
                    )
                    """);

            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS requests (
                        id TEXT PRIMARY KEY,
                        player_uuid TEXT NOT NULL,
                        player_name TEXT NOT NULL,
                        command TEXT NOT NULL,
                        url TEXT NOT NULL,
                        hash TEXT NOT NULL,
                        status TEXT NOT NULL,
                        created_at INTEGER NOT NULL,
                        delivered BOOLEAN NOT NULL DEFAULT FALSE
                    )
                    """);

            stmt.execute("""
                    CREATE INDEX IF NOT EXISTS idx_requests_player_status
                    ON requests(player_uuid, status)
                    """);
        }
    }

    /**
     * Upgrades existing databases. The applied version is kept in SQLite's {@code user_version}
     * header field, so each step runs exactly once per database.
     */
    private void migrate() throws Exception {
        int version;
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery("PRAGMA user_version")) {
            version = rs.next() ? rs.getInt(1) : 0;
        }

        if (version < 1) {
            // requests.delivered existed before anything wrote it, so every finished request reads as
            // undelivered. Those decisions were already handled by the old code (or dropped, for
            // offline players); mark them delivered so they aren't replayed when players join.
            connection.setAutoCommit(false);
            try (Statement stmt = connection.createStatement()) {
                stmt.executeUpdate("UPDATE requests SET delivered = TRUE WHERE status != 'PENDING'");
                stmt.execute("PRAGMA user_version = 1");
                connection.commit();
            } catch (Exception e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    public Connection getConnection() {
        return connection;
    }

    public void close() throws Exception {
        connection.close();
    }
}