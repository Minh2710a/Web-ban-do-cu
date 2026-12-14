package vn.vongmoi.tools;

import vn.vongmoi.config.ProjectPaths;
import vn.vongmoi.repository.MariaDbStore;


import java.net.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;

/** Starts only this project's local MariaDB instance, or reports its status. */
public final class DbLocal {
    public static void main(String[] args) throws Exception {
        Class.forName("org.mariadb.jdbc.Driver");
        String command=args.length==0?"start":args[0];
        Path config=ProjectPaths.resolve("database/runtime/data/my.ini").toAbsolutePath();
        if(command.equals("stop")) {
            Properties p=MariaDbStore.readConfig("database/config/mariadb-admin.local.properties");
            try(Connection c=DriverManager.getConnection(p.getProperty("url"),p.getProperty("user"),p.getProperty("password"))) {
                try(Statement s=c.createStatement(); ResultSet r=s.executeQuery("SELECT @@port,@@datadir")) {
                    r.next(); if(r.getInt(1)!=3307 || !Paths.get(r.getString(2)).toAbsolutePath().normalize().equals(config.getParent())) throw new IllegalStateException("Không phải instance MariaDB riêng của dự án.");
                }
                try(Statement s=c.createStatement()) { s.execute("SHUTDOWN"); }
            }
            System.out.println("Đã dừng MariaDB riêng ở cổng 3307."); return;
        }
        if(reachable()) { verify(); System.out.println("MariaDB của dự án đã chạy ở cổng 3307."); return; }
        if(command.equals("status")) throw new IllegalStateException("MariaDB riêng chưa chạy.");
        if(!Files.exists(config)) throw new IllegalStateException("Chưa khởi tạo instance riêng. Xem database/README.md.");
        Path executable=Paths.get(System.getenv().getOrDefault("MARIADB_BIN","C:/Program Files/MariaDB 11.4/bin/mariadbd.exe"));
        if(!Files.exists(executable)) throw new IllegalStateException("Không tìm thấy mariadbd. Đặt biến MARIADB_BIN.");
        Path log=ProjectPaths.resolve("database/runtime/mariadb.log").toAbsolutePath();
        Process p=new ProcessBuilder(executable.toString(),"--defaults-file="+config,"--bind-address=127.0.0.1","--port=3307","--console").redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile())).start();
        for(int i=0;i<40;i++) { if(reachable()) { verify(); System.out.println("Đã khởi động MariaDB riêng ở cổng 3307."); return; } if(!p.isAlive()) throw new IllegalStateException("MariaDB không khởi động được. Xem database/runtime/mariadb.log."); Thread.sleep(250); }
        throw new IllegalStateException("MariaDB chưa sẵn sàng. Xem database/runtime/mariadb.log.");
    }
    private static boolean reachable() { try(Socket socket=new Socket()) { socket.connect(new InetSocketAddress("127.0.0.1",3307),300); return true; } catch(Exception e) { return false; } }
    private static void verify() throws Exception {
        Properties p=MariaDbStore.readConfig("database/config/database.local.properties");
        try(Connection c=DriverManager.getConnection(p.getProperty("url"),p.getProperty("user"),p.getProperty("password")); Statement s=c.createStatement(); ResultSet r=s.executeQuery("SELECT @@port,DATABASE(),@@datadir")) {
            r.next(); if(r.getInt(1)!=3307 || !"vong_moi".equals(r.getString(2)) || !Paths.get(r.getString(3)).toAbsolutePath().normalize().equals(ProjectPaths.resolve("database/runtime/data").toAbsolutePath().normalize())) throw new IllegalStateException("Cổng 3307 không phải database của dự án.");
        }
    }
}
