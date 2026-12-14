// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.storage;

import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Before delivery was implemented, nothing wrote requests.delivered, so every finished request in
 * an existing database reads as undelivered. Upgrading must not replay those old decisions.
 */
class DatabaseManagerMigrationTest {

    @TempDir
    Path dataFolder;

    private final JavaPlugin plugin = mock(JavaPlugin.class);
    private final UUID player = UUID.randomUUID();

    @BeforeEach
    void usePluginFolder() {
        when(plugin.getDataFolder()).thenReturn(dataFolder.toFile());
    }

    @Test
    void existingDecisionsAreMarkedDeliveredButPendingRequestsAreNot() throws Exception {
        createOldDatabase();

        DatabaseManager database = new DatabaseManager(plugin);
        RequestRepository requests = new RequestRepository(database.getConnection());

        assertTrue(requests.findUndelivered(player).isEmpty(), "old decisions must not be replayed");

        // A request that was still pending during the upgrade is delivered once it is decided.
        requests.updateStatus("pending", RequestStatus.APPROVED);
        assertEquals(1, requests.findUndelivered(player).size());
        assertEquals(1, userVersion(database.getConnection()));
        database.close();
    }

    @Test
    void migrationRunsOnlyOnce() throws Exception {
        createOldDatabase();
        new DatabaseManager(plugin).close();

        DatabaseManager database = new DatabaseManager(plugin);
        RequestRepository requests = new RequestRepository(database.getConnection());
        requests.updateStatus("pending", RequestStatus.REJECTED);
        database.close();

        // Restarting the server must not mark the new, undelivered decision as delivered.
        database = new DatabaseManager(plugin);
        requests = new RequestRepository(database.getConnection());
        assertEquals(1, requests.findUndelivered(player).size());
        database.close();
    }

    @Test
    void freshDatabaseStartsAtTheCurrentVersion() throws Exception {
        DatabaseManager database = new DatabaseManager(plugin);
        assertEquals(1, userVersion(database.getConnection()));
        database.close();
    }

    @Test
    void markDeliveredRemovesTheRequestFromUndelivered() throws Exception {
        DatabaseManager database = new DatabaseManager(plugin);
        RequestRepository requests = new RequestRepository(database.getConnection());
        requests.insert(new ModerationRequest("r1", player.toString(), "TestPlayer", "/imageframe create a u 1 1",
                "u", "h", RequestStatus.PENDING, 1L));
        requests.updateStatus("r1", RequestStatus.APPROVED);
        assertEquals(1, requests.findUndelivered(player).size());

        requests.markDelivered("r1");
        assertTrue(requests.findUndelivered(player).isEmpty());

        requests.updateStatus("r1", RequestStatus.REJECTED);
        assertEquals(RequestStatus.REJECTED, requests.findUndelivered(player).get(0).status());
        database.close();
    }

    /** A database as the plugin left it before this change: schema version 0, delivered never set. */
    private void createOldDatabase() throws Exception {
        String url = "jdbc:sqlite:" + dataFolder.resolve("database.db").toAbsolutePath();
        try (Connection connection = DriverManager.getConnection(url);
             Statement stmt = connection.createStatement()) {
            stmt.execute("""
                    CREATE TABLE requests (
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
            String insert = "INSERT INTO requests(id,player_uuid,player_name,command,url,hash,status,created_at)"
                    + " VALUES(?,?,'TestPlayer','/imageframe create a u 1 1','u',?,?,1)";
            for (String[] row : new String[][]{{"approved", "APPROVED"}, {"rejected", "REJECTED"}, {"pending", "PENDING"}}) {
                try (PreparedStatement ps = connection.prepareStatement(insert)) {
                    ps.setString(1, row[0]);
                    ps.setString(2, player.toString());
                    ps.setString(3, "h-" + row[0]);
                    ps.setString(4, row[1]);
                    ps.executeUpdate();
                }
            }
        }
    }

    private static int userVersion(Connection connection) throws Exception {
        try (Statement stmt = connection.createStatement(); ResultSet rs = stmt.executeQuery("PRAGMA user_version")) {
            return rs.getInt(1);
        }
    }
}
