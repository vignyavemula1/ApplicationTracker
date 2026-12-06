package com.vignya.tracker.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DatabaseConfigTest {

    @Test
    void parsesNeonConnectionString() {
        var p = DatabaseConfig.parse(
                "postgresql://neondb_owner:p%40ss@ep-cool-hill-123456.ap-southeast-1.aws.neon.tech/neondb?sslmode=require&channel_binding=require");
        assertThat(p.jdbcUrl()).isEqualTo("jdbc:postgresql://ep-cool-hill-123456.ap-southeast-1.aws.neon.tech/neondb?sslmode=require");
        assertThat(p.username()).isEqualTo("neondb_owner");
        assertThat(p.password()).isEqualTo("p@ss");
    }

    @Test
    void addsSslForRemoteHostsAndKeepsPort() {
        var p = DatabaseConfig.parse("postgres://u:pw@db.example.com:6543/app");
        assertThat(p.jdbcUrl()).isEqualTo("jdbc:postgresql://db.example.com:6543/app?sslmode=require");
    }

    @Test
    void localHostNeedsNoSslAndJdbcPassesThrough() {
        assertThat(DatabaseConfig.parse("postgresql://u:pw@localhost:5432/app").jdbcUrl())
                .isEqualTo("jdbc:postgresql://localhost:5432/app");
        assertThat(DatabaseConfig.parse("jdbc:postgresql://h/db").jdbcUrl()).isEqualTo("jdbc:postgresql://h/db");
    }
}
