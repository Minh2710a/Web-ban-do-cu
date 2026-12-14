package vn.vongmoi.tools;

import vn.vongmoi.config.DatabaseConfig;
import java.sql.Connection;
import java.util.UUID;

/** Fresh PostgreSQL database per regression run; never resets an existing database. */
public final class DbTestSetup {
    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Provide the destination test config file");
        String name = "vong_moi_test_" + UUID.randomUUID().toString().replace("-", "");
        DatabaseConfig admin = DbSetup.adminConfig();
        try (Connection c = admin.connect()) { DbSetup.setup(c, admin.url, name, name, args[0]); }
    }
}
