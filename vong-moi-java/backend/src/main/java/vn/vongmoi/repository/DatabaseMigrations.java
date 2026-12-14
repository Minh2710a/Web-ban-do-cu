package vn.vongmoi.repository;

import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import vn.vongmoi.config.DatabaseConfig;

/** Runs the packaged changelog before repositories read any application tables. */
public final class DatabaseMigrations {
    private DatabaseMigrations() {}

    public static void update(DatabaseConfig config) throws Exception {
        try (java.sql.Connection connection = config.connect()) {
            Database database = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(new JdbcConnection(connection));
            try (Liquibase liquibase = new Liquibase("db/changelog/db.changelog-master.xml",
                    new ClassLoaderResourceAccessor(), database)) {
                liquibase.update(new Contexts(), new LabelExpression());
            }
        }
    }
}
