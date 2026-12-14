package vn.vongmoi.tools;

import vn.vongmoi.config.ProjectPaths;
import vn.vongmoi.repository.MariaDbStore;


import java.io.*;
import java.nio.file.*;
import java.security.SecureRandom;
import java.sql.*;
import java.util.*;

/** Local setup tool. Credentials are generated into ignored config files, never printed. */
public final class DbSetup {
    public static void main(String[] args) throws Exception {
        Class.forName("org.mariadb.jdbc.Driver");
        boolean bootstrap=Arrays.asList(args).contains("--bootstrap-local");
        Path adminFile=ProjectPaths.resolve(System.getenv().getOrDefault("DB_ADMIN_CONFIG","database/config/mariadb-admin.local.properties"));
        Properties admin=MariaDbStore.readConfig(adminFile.toString());
        String url=System.getenv().getOrDefault("DB_ADMIN_URL",admin.getProperty("url","jdbc:mariadb://127.0.0.1:3307/?connectTimeout=5000"));
        String user=System.getenv().getOrDefault("DB_ADMIN_USER",admin.getProperty("user","root"));
        String password=System.getenv().getOrDefault("DB_ADMIN_PASSWORD",admin.getProperty("password",""));
        try(Connection c=DriverManager.getConnection(url,user,password)) {
            if(bootstrap) {
                try(Statement s=c.createStatement(); ResultSet r=s.executeQuery("SELECT @@port,@@datadir")) {
                    r.next(); Path expected=ProjectPaths.resolve("database/runtime/data").toAbsolutePath().normalize(); Path actual=Paths.get(r.getString(2)).toAbsolutePath().normalize();
                    if(r.getInt(1)!=3307 || !expected.equals(actual)) throw new IllegalStateException("Bootstrap chỉ được phép với instance riêng tại database/runtime/data:3307.");
                }
                // The fresh Windows instance grants PUBLIC access to test schemas by default.
                // Remove those defaults only on this verified project-owned instance.
                List<String> publicSchemas=new ArrayList<>();
                try(Statement s=c.createStatement(); ResultSet r=s.executeQuery("SHOW GRANTS FOR PUBLIC")) {
                    while(r.next()) {
                        java.util.regex.Matcher m=java.util.regex.Pattern.compile(" ON `([^`]+)`\\.\\* TO PUBLIC").matcher(r.getString(1));
                        if(m.find() && (m.group(1).equals("test") || m.group(1).equals("test\\_%"))) publicSchemas.add(m.group(1));
                    }
                }
                for(String schema:publicSchemas) try(Statement s=c.createStatement()) { s.execute("REVOKE ALL PRIVILEGES ON `"+schema+"`.* FROM PUBLIC"); }
            }
            setup(c,url,"vong_moi","vong_moi_app","database/config/database.local.properties");
            setup(c,url,"vong_moi_test","vong_moi_test","database/config/database-test.local.properties");
            if(bootstrap && !Files.exists(adminFile)) {
                String newPassword=secret(); Properties p=new Properties(); p.setProperty("url",url); p.setProperty("user",user); p.setProperty("password",newPassword);
                Path pending=adminFile.resolveSibling("admin-pending.local.properties"); writeConfig(pending,p);
                try(Statement s=c.createStatement()) { s.execute("ALTER USER 'root'@'localhost' IDENTIFIED BY '"+newPassword+"'"); }
                Files.move(pending,adminFile,StandardCopyOption.REPLACE_EXISTING);
                System.out.println("Đã đặt mật khẩu ngẫu nhiên cho root của instance riêng; cấu hình lưu cục bộ.");
            }
            System.out.println("MariaDB sẵn sàng: vong_moi và vong_moi_test. Không thay đổi database khác.");
        }
    }
    private static void setup(Connection admin,String adminUrl,String database,String appUser,String configFile) throws Exception {
        // Database and account identifiers are constants above, never visitor-controlled.
        Path file=ProjectPaths.resolve(configFile); Properties config=MariaDbStore.readConfig(configFile);
        String appPassword=config.getProperty("password"); boolean newConfig=appPassword==null;
        if(newConfig) appPassword=secret();
        try(Statement s=admin.createStatement()) { s.execute("CREATE DATABASE IF NOT EXISTS `"+database+"` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci"); }
        admin.setCatalog(database);
        String sql=Files.readString(ProjectPaths.resolve("database/schema.sql")).replaceAll("(?m)^\\s*--.*$","");
        for(String statement:sql.split(";")) if(!statement.trim().isEmpty()) try(Statement s=admin.createStatement()) { s.execute(statement.trim()); }
        // Never overwrite an existing account's password if local credentials were lost.
        boolean exists;
        try(PreparedStatement p=admin.prepareStatement("SELECT 1 FROM mysql.user WHERE User=? AND Host='localhost'")) { p.setString(1,appUser); try(ResultSet r=p.executeQuery()) { exists=r.next(); } }
        if(exists && newConfig) throw new IllegalStateException("Tài khoản "+appUser+" đã tồn tại. Cần khôi phục "+configFile+"; không tự đặt lại mật khẩu.");
        if(!exists) try(Statement s=admin.createStatement()) { if(!appPassword.matches("[a-f0-9]{64}")) throw new IllegalStateException("New account requires generated password"); s.execute("CREATE USER '"+appUser+"'@'localhost' IDENTIFIED BY '"+appPassword+"'"); }
        try(Statement s=admin.createStatement()) { s.execute("GRANT SELECT,INSERT,UPDATE,DELETE ON `"+database+"`.* TO '"+appUser+"'@'localhost'"); }
        String prefix=adminUrl.substring(0,adminUrl.indexOf('/',"jdbc:mariadb://".length()));
        config.setProperty("url",prefix+"/"+database+"?connectTimeout=5000&socketTimeout=15000"); config.setProperty("user",appUser); config.setProperty("password",appPassword);
        try(Connection check=DriverManager.getConnection(config.getProperty("url"),appUser,appPassword); Statement s=check.createStatement(); ResultSet r=s.executeQuery("SELECT COUNT(*) FROM app_state")) { r.next(); }
        writeConfig(file,config); System.out.println("Đã chuẩn bị "+database+" với tài khoản ứng dụng giới hạn trong database này.");
    }
    private static String secret() { byte[] bytes=new byte[32]; new SecureRandom().nextBytes(bytes); StringBuilder b=new StringBuilder(); for(byte v:bytes) b.append(String.format("%02x",v)); return b.toString(); }
    private static void writeConfig(Path file,Properties p) throws IOException { Files.createDirectories(file.toAbsolutePath().getParent()); try(Writer w=Files.newBufferedWriter(file)) { p.store(w,"LOCAL ONLY - database credentials. Do not commit or share."); } }
}
