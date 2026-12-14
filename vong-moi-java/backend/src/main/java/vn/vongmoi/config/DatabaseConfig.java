package vn.vongmoi.config;

import java.io.*;
import java.nio.file.*;
import java.sql.*;
import java.util.Properties;

/** Shared JDBC settings for the application and database tools. */
public final class DatabaseConfig {
    public static final String DEFAULT_FILE = "database/config/postgresql.local.properties";
    public final String url, user, password;

    public DatabaseConfig(String url, String user, String password) {
        if (!url.startsWith("jdbc:postgresql://") || user.isEmpty()) {
            throw new IllegalArgumentException("Configure a PostgreSQL JDBC URL and user. See database/README.md.");
        }
        this.url = url;
        this.user = user;
        this.password = password;
    }

    public static DatabaseConfig load() throws IOException {
        Properties p = read(AppConfig.env("DB_CONFIG", DEFAULT_FILE));
        return new DatabaseConfig(AppConfig.env("DB_URL", p.getProperty("url", "")),
            AppConfig.env("DB_USER", p.getProperty("user", "")),
            AppConfig.env("DB_PASSWORD", p.getProperty("password", "")));
    }

    public static Properties read(String path) throws IOException {
        Properties p = new Properties();
        Path file = ProjectPaths.resolve(path);
        if (Files.exists(file)) try (Reader r = Files.newBufferedReader(file)) { p.load(r); }
        return p;
    }

    public Connection connect() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }
}
