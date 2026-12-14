package vn.vongmoi.tools;

import vn.vongmoi.repository.MariaDbStore;


import java.sql.*;
import java.util.*;

/** Read-only diagnostic. Never prints passwords or password hashes. */
public final class DbCheck {
    public static void main(String[] args) throws Exception {
        Class.forName("org.mariadb.jdbc.Driver");
        Properties p=MariaDbStore.readConfig(System.getenv().getOrDefault("DB_CONFIG","database/config/database.local.properties"));
        try(Connection c=DriverManager.getConnection(p.getProperty("url"),p.getProperty("user"),p.getProperty("password"))) {
            try(Statement s=c.createStatement(); ResultSet r=s.executeQuery("SELECT DATABASE(),@@port,VERSION()")) { r.next(); System.out.println("Database: "+r.getString(1)+" | Port: "+r.getInt(2)+" | MariaDB: "+r.getString(3)); }
            for(String table:new String[]{"users","listings","listing_images","conversations","messages","favorites","reviews","reports"}) {
                try(Statement s=c.createStatement(); ResultSet r=s.executeQuery("SELECT COUNT(*) FROM "+table)) { r.next(); System.out.println(table+": "+r.getInt(1)); }
            }
            try(Statement s=c.createStatement(); ResultSet r=s.executeQuery("SELECT COUNT(*) FROM messages m JOIN conversations c ON c.id=m.conversation_id WHERE m.sender_id NOT IN (c.buyer_id,c.seller_id)")) { r.next(); if(r.getInt(1)!=0) throw new IllegalStateException("Invalid message membership"); }
            try(Statement s=c.createStatement(); ResultSet r=s.executeQuery("SELECT COUNT(*) FROM conversations WHERE id IN ('demo-chat-minh','demo-chat-linh','demo-chat-nam','demo-chat-balo')")) { r.next(); if(r.getInt(1)!=4) throw new IllegalStateException("Expected four demo conversations"); }
            try(Statement s=c.createStatement(); ResultSet r=s.executeQuery("SHOW GRANTS")) { while(r.next()) { String grant=r.getString(1); if(grant.contains("ALL PRIVILEGES") || grant.contains("WITH GRANT OPTION") || grant.contains("CREATE,")) throw new IllegalStateException("Application database privileges are too broad: "+grant.replaceAll("(?i)IDENTIFIED.*","[authentication omitted]")); } }
            System.out.println("PASS: sample conversations, message membership and restricted database account.");
        }
    }
}
