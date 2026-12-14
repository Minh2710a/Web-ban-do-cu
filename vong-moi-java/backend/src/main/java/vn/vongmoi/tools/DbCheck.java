package vn.vongmoi.tools;

import vn.vongmoi.config.DatabaseConfig;
import java.sql.*;

/** Read-only diagnostic; never prints user records, credentials or password hashes. */
public final class DbCheck {
    public static void main(String[] args) throws Exception {
        try (Connection c = DatabaseConfig.load().connect(); Statement s = c.createStatement()) {
            try (ResultSet r = s.executeQuery("SELECT current_database(),inet_server_port(),version()")) {
                r.next(); System.out.println("Database: " + r.getString(1) + " | Port: " + r.getInt(2) + " | " + r.getString(3));
            }
            for (String table : new String[]{"users", "listings", "listing_images", "conversations", "messages", "favorites", "reviews", "reports", "databasechangelog"}) {
                try (ResultSet r = s.executeQuery("SELECT COUNT(*) FROM " + table)) { r.next(); System.out.println(table + ": " + r.getInt(1)); }
            }
            try (ResultSet r = s.executeQuery("SELECT rolsuper,rolcreatedb,rolcreaterole FROM pg_roles WHERE rolname=current_user")) {
                r.next(); if (r.getBoolean(1) || r.getBoolean(2) || r.getBoolean(3)) throw new IllegalStateException("Use a project-scoped role, not an administrator.");
            }
            try (ResultSet r = s.executeQuery("SELECT COUNT(*) FROM messages m JOIN conversations c ON c.id=m.conversation_id WHERE m.sender_id NOT IN (c.buyer_id,c.seller_id)")) {
                r.next(); if (r.getInt(1) != 0) throw new IllegalStateException("Invalid message membership");
            }
            System.out.println("PASS: PostgreSQL schema, Liquibase history and non-admin application role.");
        }
    }
}