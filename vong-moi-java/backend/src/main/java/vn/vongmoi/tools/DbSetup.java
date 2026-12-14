package vn.vongmoi.tools;

import vn.vongmoi.config.AppConfig;
import vn.vongmoi.config.DatabaseConfig;
import vn.vongmoi.config.ProjectPaths;
import vn.vongmoi.repository.DatabaseMigrations;
import java.io.*;
import java.nio.file.*;
import java.security.SecureRandom;
import java.sql.*;
import java.util.*;

/** Creates project databases and non-superuser owners; credentials stay in ignored files. */
public final class DbSetup {
    public static final String ADMIN_FILE = "database/config/postgresql-admin.local.properties";

    public static void main(String[] args) throws Exception {
        if (Arrays.asList(args).contains("--bootstrap-local")) DbLocal.main(new String[]{"init"});
        DatabaseConfig admin = adminConfig();
        try (Connection c = admin.connect()) {
            setup(c, admin.url, "vong_moi", "vong_moi_app", DatabaseConfig.DEFAULT_FILE);
            setup(c, admin.url, "vong_moi_test", "vong_moi_test", "database/config/postgresql-test.local.properties");
        }
        System.out.println("PostgreSQL ready: vong_moi and vong_moi_test. Liquibase migrations applied.");
    }

    public static DatabaseConfig adminConfig() throws IOException {
        Properties p = DatabaseConfig.read(AppConfig.env("DB_ADMIN_CONFIG", ADMIN_FILE));
        return new DatabaseConfig(AppConfig.env("DB_ADMIN_URL", p.getProperty("url", "jdbc:postgresql://127.0.0.1:5432/postgres")),
            AppConfig.env("DB_ADMIN_USER", p.getProperty("user", "postgres")),
            AppConfig.env("DB_ADMIN_PASSWORD", p.getProperty("password", "")));
    }

    static void setup(Connection admin, String adminUrl, String database, String user, String file) throws Exception {
        // Identifiers are fixed constants, never request input.
        Properties p = DatabaseConfig.read(file);
        boolean exists;
        try (PreparedStatement s = admin.prepareStatement("SELECT 1 FROM pg_roles WHERE rolname=?")) {
            s.setString(1, user);
            try (ResultSet r = s.executeQuery()) { exists = r.next(); }
        }
        if (exists && !p.containsKey("password")) throw new IllegalStateException("Restore " + file + "; refusing to reset existing role " + user);
        if (!exists) {
            String password = secret();
            p.setProperty("password", password);
            p.setProperty("user", user);
            p.setProperty("url", databaseUrl(adminUrl, database));
            writeConfig(file, p);
            try (Statement s = admin.createStatement()) {
                s.execute("CREATE ROLE " + user + " LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE PASSWORD '" + password + "'");
            }
        }
        try (PreparedStatement s = admin.prepareStatement("SELECT pg_get_userbyid(datdba) FROM pg_database WHERE datname=?")) {
            s.setString(1, database);
            try (ResultSet r = s.executeQuery()) {
                if (r.next()) {
                    if (!user.equals(r.getString(1))) throw new IllegalStateException("Database " + database + " has another owner; refusing to change it.");
                    exists = true;
                } else exists = false;
            }
        }
        if (!exists) try (Statement s = admin.createStatement()) {
            s.execute("CREATE DATABASE " + database + " OWNER " + user + " ENCODING 'UTF8' TEMPLATE template0");
        }
        p.setProperty("url", databaseUrl(adminUrl, database));
        p.setProperty("user", user);
        DatabaseMigrations.update(new DatabaseConfig(p.getProperty("url"), user, p.getProperty("password")));
        writeConfig(file, p);
        System.out.println("Prepared " + database + "; connection saved in " + file);
    }

    private static String databaseUrl(String url, String database) {
        int slash = url.indexOf('/', "jdbc:postgresql://".length());
        if (slash < 0) throw new IllegalArgumentException("DB_ADMIN_URL must include /postgres");
        int query = url.indexOf('?', slash);
        return url.substring(0, slash + 1) + database + (query < 0 ? "?connectTimeout=5&socketTimeout=30" : url.substring(query));
    }

    static String secret() {
        byte[] bytes = new byte[32]; new SecureRandom().nextBytes(bytes);
        StringBuilder b = new StringBuilder(); for (byte v : bytes) b.append(String.format("%02x", v));
        return b.toString();
    }

    static void writeConfig(String file, Properties p) throws IOException {
        Path path = ProjectPaths.resolve(file);
        Files.createDirectories(path.getParent());
        try (Writer w = Files.newBufferedWriter(path)) { p.store(w, "LOCAL ONLY - do not commit or share credentials."); }
    }
}
