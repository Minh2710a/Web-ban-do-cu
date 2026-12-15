package vn.vongmoi.tools;

import vn.vongmoi.config.DatabaseConfig;
import vn.vongmoi.config.ProjectPaths;
import java.net.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;

/** Manages only the project-owned PostgreSQL cluster at loopback:5434. */
public final class DbLocal {
    private static final Path DATA = ProjectPaths.resolve("database/runtime/postgresql-data");
    private static final Path BIN = Paths.get(System.getenv().getOrDefault("POSTGRES_BIN", "C:/Program Files/PostgreSQL/18/bin"));
    private static final String LOCAL_ADMIN = "database/config/postgresql-local-admin.local.properties";

    public static void main(String[] args) throws Exception {
        String command = args.length == 0 ? "status" : args[0];
        if (!Arrays.asList("init", "start", "stop", "status").contains(command)) throw new IllegalArgumentException("Use init, start, stop or status");
        if (command.equals("init") && !Files.exists(DATA.resolve("PG_VERSION"))) {
            if (reachable()) throw new IllegalStateException("Port 5434 is already in use; refusing to initialize.");
            Properties p = DatabaseConfig.read(LOCAL_ADMIN);
            if (!p.containsKey("password")) {
                p.setProperty("url", "jdbc:postgresql://127.0.0.1:5434/postgres?connectTimeout=5");
                p.setProperty("user", "vong_moi_local_admin");
                p.setProperty("password", DbSetup.secret());
                DbSetup.writeConfig(LOCAL_ADMIN, p);
            }
            Files.createDirectories(DATA.getParent());
            Path passwordFile = DATA.getParent().resolve("initdb-password.local.properties");
            try {
                Files.writeString(passwordFile, p.getProperty("password"));
                run("initdb", "-D", DATA.toString(), "-U", p.getProperty("user"), "--pwfile=" + passwordFile,
                    "--auth=scram-sha-256", "--encoding=UTF8", "--locale=C");
            } finally { Files.deleteIfExists(passwordFile); }
        }
        if (command.equals("stop")) {
            if (!reachable()) { System.out.println("Project PostgreSQL is already stopped."); return; }
            verify();
            run("pg_ctl", "-D", DATA.toString(), "-m", "fast", "-w", "stop");
            return;
        }
        if (!reachable()) {
            if (command.equals("status")) throw new IllegalStateException("Project PostgreSQL is not running on port 5434.");
            if (!Files.exists(DATA.resolve("PG_VERSION"))) throw new IllegalStateException("Run scripts/setup-db.bat --bootstrap-local first.");
            run("pg_ctl", "-D", DATA.toString(), "-l", DATA.getParent().resolve("postgresql.log").toString(),
                "-o", "-h 127.0.0.1 -p 5434", "-w", "start");
        }
        verify();
        if (command.equals("init") && !Files.exists(ProjectPaths.resolve(DbSetup.ADMIN_FILE))) {
            DbSetup.writeConfig(DbSetup.ADMIN_FILE, DatabaseConfig.read(LOCAL_ADMIN));
        }
        System.out.println("Project PostgreSQL ready at 127.0.0.1:5434.");
    }

    private static boolean reachable() {
        try (Socket s = new Socket()) { s.connect(new InetSocketAddress("127.0.0.1", 5434), 300); return true; }
        catch (Exception e) { return false; }
    }

    private static void verify() throws Exception {
        Properties p = DatabaseConfig.read(LOCAL_ADMIN);
        DatabaseConfig config = new DatabaseConfig(p.getProperty("url", ""), p.getProperty("user", ""), p.getProperty("password", ""));
        try (Connection c = config.connect(); Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT inet_server_port(),current_setting('data_directory')")) {
            r.next();
            if (r.getInt(1) != 5434 || !Paths.get(r.getString(2)).toAbsolutePath().normalize().equals(DATA)) {
                throw new IllegalStateException("Port 5434 is not this project's cluster; refusing to manage it.");
            }
        }
    }

    private static void run(String tool, String... args) throws Exception {
        String suffix = System.getProperty("os.name").startsWith("Windows") ? ".exe" : "";
        List<String> command = new ArrayList<>(); command.add(BIN.resolve(tool + suffix).toString()); command.addAll(Arrays.asList(args));
        Process p = new ProcessBuilder(command).inheritIO().start();
        if (p.waitFor() != 0) throw new IllegalStateException(tool + " failed. See database/runtime/postgresql.log.");
    }
}