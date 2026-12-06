package com.vignya.tracker.config;

import com.zaxxer.hikari.HikariDataSource;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Uses PostgreSQL when the DATABASE_URL environment variable is set.
 * Accepts the connection string exactly as Neon, Render or Supabase show it,
 * for example postgresql://user:password@host/dbname?sslmode=require
 * (a jdbc:postgresql:// URL also works).
 */
@Configuration
@ConditionalOnProperty(name = "DATABASE_URL")
public class DatabaseConfig {

    private static final Logger log = LoggerFactory.getLogger(DatabaseConfig.class);

    @Bean
    public DataSource dataSource(@Value("${DATABASE_URL}") String databaseUrl) {
        ParsedUrl parsed = parse(databaseUrl.trim());
        HikariDataSource ds = new HikariDataSource();
        ds.setDriverClassName("org.postgresql.Driver");
        ds.setJdbcUrl(parsed.jdbcUrl());
        if (parsed.username() != null) ds.setUsername(parsed.username());
        if (parsed.password() != null) ds.setPassword(parsed.password());
        // Small pool: free database plans allow few connections.
        ds.setMaximumPoolSize(5);
        ds.setMinimumIdle(0);
        ds.setIdleTimeout(120_000);
        ds.setMaxLifetime(280_000);
        log.info("Using PostgreSQL at {}", parsed.host());
        return ds;
    }

    record ParsedUrl(String jdbcUrl, String username, String password, String host) {}

    static ParsedUrl parse(String url) {
        if (url.startsWith("jdbc:")) {
            return new ParsedUrl(url, null, null, "(jdbc url)");
        }
        URI uri = URI.create(url.replaceFirst("^postgres(ql)?://", "http://"));
        String user = null;
        String pass = null;
        if (uri.getRawUserInfo() != null) {
            String[] parts = uri.getRawUserInfo().split(":", 2);
            user = decode(parts[0]);
            if (parts.length > 1) pass = decode(parts[1]);
        }
        String hostPort = uri.getHost() + (uri.getPort() > 0 ? ":" + uri.getPort() : "");
        String query = uri.getRawQuery() == null ? "" : uri.getRawQuery();
        // channel_binding is a libpq option the JDBC driver does not need.
        query = String.join("&", java.util.Arrays.stream(query.split("&"))
                .filter(p -> !p.isBlank() && !p.startsWith("channel_binding="))
                .toList());
        if (!query.contains("sslmode=") && !uri.getHost().matches("localhost|127\\.0\\.0\\.1|postgres|db")) {
            query = query.isEmpty() ? "sslmode=require" : query + "&sslmode=require";
        }
        String jdbc = "jdbc:postgresql://" + hostPort + uri.getRawPath() + (query.isEmpty() ? "" : "?" + query);
        return new ParsedUrl(jdbc, user, pass, uri.getHost());
    }

    private static String decode(String s) {
        return URLDecoder.decode(s, StandardCharsets.UTF_8);
    }
}
