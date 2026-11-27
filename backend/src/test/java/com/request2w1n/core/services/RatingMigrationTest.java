package com.request2w1n.core.services;

import static org.junit.jupiter.api.Assertions.*;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import java.sql.DriverManager;
import java.util.UUID;

class RatingMigrationTest {
    @Test
    void upgradesExistingUsersAndRefreshTokensWithoutChangingThem() throws Exception {
        String url =
                System.getenv()
                        .getOrDefault(
                                "COMPETITIVE_TEST_DB_URL",
                                "jdbc:h2:mem:migration;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        String user = System.getenv().getOrDefault("COMPETITIVE_TEST_DB_USER", "sa");
        String password = System.getenv().getOrDefault("COMPETITIVE_TEST_DB_PASSWORD", "");
        String schema = "rating_upgrade_" + UUID.randomUUID().toString().replace("-", "");
        Flyway.configure()
                .dataSource(url, user, password)
                .schemas(schema)
                .defaultSchema(schema)
                .target("1")
                .load()
                .migrate();
        try (var connection = DriverManager.getConnection(url, user, password);
                var sql = connection.createStatement()) {
            connection.setSchema(schema);
            sql.executeUpdate(
                    "INSERT INTO users(id,email,password,role) VALUES"
                        + " (501,'existing@example.test','existing-password-hash','USER')");
            sql.executeUpdate(
                    "INSERT INTO refresh_token(id,token_hash,user_id,role,is_active,expires_at)"
                        + " VALUES (501,'existing-token-hash',501,'USER',true,'2027-01-01"
                        + " 00:00:00')");
        }
        Flyway.configure()
                .dataSource(url, user, password)
                .schemas(schema)
                .defaultSchema(schema)
                .load()
                .migrate();
        try (var connection = DriverManager.getConnection(url, user, password);
                var sql = connection.createStatement()) {
            connection.setSchema(schema);
            try (var row =
                    sql.executeQuery(
                            "SELECT email,password,rating,played FROM users JOIN player_rating ON"
                                + " users.id=player_rating.user_id WHERE users.id=501")) {
                assertTrue(row.next());
                assertEquals("existing@example.test", row.getString(1));
                assertEquals("existing-password-hash", row.getString(2));
                assertEquals(1000, row.getInt(3));
                assertEquals(0, row.getInt(4));
            }
            try (var row =
                    sql.executeQuery(
                            "SELECT token_hash,is_active FROM refresh_token WHERE id=501")) {
                assertTrue(row.next());
                assertEquals("existing-token-hash", row.getString(1));
                assertTrue(row.getBoolean(2));
            }
        }
    }
}
