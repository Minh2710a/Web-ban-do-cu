package vn.vongmoi.tools;

import vn.vongmoi.config.DatabaseConfig;
import vn.vongmoi.repository.DatabaseMigrations;

/** Applies pending Liquibase changes without starting the web server. */
public final class DbMigrate {
    public static void main(String[] args) throws Exception {
        DatabaseMigrations.update(DatabaseConfig.load());
        System.out.println("Liquibase migrations complete.");
    }
}