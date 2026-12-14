package vn.vongmoi.repository;

import vn.vongmoi.config.DatabaseConfig;
import vn.vongmoi.config.AppConfig;
import vn.vongmoi.util.Json;


import java.sql.*;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/** JDBC persistence; no application JSON blob is stored in the database. */
public final class PostgresStore {
    private final DatabaseConfig config;
    private Connection transaction;
    private Map<String,Map<String,String>> baseline;
    private static final Calendar UTC=Calendar.getInstance(TimeZone.getTimeZone("UTC"));
    // key:column:type; s=string, n=integer, b=boolean, t=UTC timestamp.
    private static final LinkedHashMap<String,String> TABLES=new LinkedHashMap<>();
    static {
        TABLES.put("users","id:id:s,name:name:s,email:email:s,password:password_hash:s,role:role:s,verified:verified:b,blocked:blocked:b,created:created_at:t,verifyHash:verify_hash:s,verifyUntil:verify_until:n");
        TABLES.put("listings","id:id:s,sellerId:seller_id:s,title:title:s,description:description:s,category:category:s,mode:mode:s,price:price:n,condition:condition_percent:n,location:location:s,status:status:s,reason:reason:s,created:created_at:t");
        TABLES.put("conversations","id:id:s,buyerId:buyer_id:s,sellerId:seller_id:s,listingId:listing_id:s,offerId:offer_id:s,status:status:s,created:created_at:t,completedAt:completed_at:t");
        TABLES.put("messages","id:id:s,conversationId:conversation_id:s,senderId:sender_id:s,text:text:s,created:created_at:t");
        TABLES.put("favorites","id:id:s,userId:user_id:s,listingId:listing_id:s");
        TABLES.put("reviews","id:id:s,conversationId:conversation_id:s,sellerId:seller_id:s,buyerId:buyer_id:s,rating:rating:n,comment:comment:s,created:created_at:t");
        TABLES.put("reports","id:id:s,listingId:listing_id:s,reporterId:reporter_id:s,reason:reason:s,status:status:s,created:created_at:t");
    }
    public PostgresStore() throws Exception {
        config = DatabaseConfig.load();
        if (Boolean.parseBoolean(AppConfig.env("LIQUIBASE_ENABLED", "true"))) DatabaseMigrations.update(config);
    }
    public void begin(boolean write) throws SQLException {
        if(transaction!=null) throw new IllegalStateException("Transaction already open");
        transaction=config.connect();
        try {
            // Writers take the coordinating lock before reading; readers get one stable snapshot.
            transaction.setTransactionIsolation(write ? Connection.TRANSACTION_READ_COMMITTED : Connection.TRANSACTION_REPEATABLE_READ);
            try(Statement s=transaction.createStatement()) { s.execute("SET TIME ZONE 'UTC'"); }
            transaction.setAutoCommit(false);
            if(write) try(Statement s=transaction.createStatement()) { s.execute("LOCK TABLE app_state IN EXCLUSIVE MODE"); }
            baseline=new LinkedHashMap<>();
        } catch(SQLException e) { rollback(); throw e; }
    }
    public Map<String,Object> load() throws SQLException {
        Map<String,Object> data=new LinkedHashMap<>();
        try(Statement s=transaction.createStatement(); ResultSet r=s.executeQuery("SELECT schema_version,demo,demo_chat_version FROM app_state WHERE id=1")) {
            if(!r.next()) return null;
            data.put("schema",r.getLong(1)); data.put("demo",r.getBoolean(2)); data.put("demoChatVersion",r.getLong(3));
        }
        for(Map.Entry<String,String> entry:TABLES.entrySet()) {
            String table=entry.getKey(); List<Map<String,Object>> rows=new ArrayList<>(); String[][] fields=fields(entry.getValue());
            String order=Arrays.stream(fields).anyMatch(f->f[1].equals("created_at"))?"created_at,id":"id";
            try(Statement s=transaction.createStatement(); ResultSet r=s.executeQuery("SELECT * FROM "+table+" ORDER BY "+order)) {
                while(r.next()) {
                    Map<String,Object> row=new LinkedHashMap<>();
                    for(String[] f:fields) {
                        Object value;
                        switch(f[2]) {
                            case "b": value=r.getBoolean(f[1]); break;
                            case "n": value=r.getLong(f[1]); break;
                            case "t": Timestamp ts=r.getTimestamp(f[1],UTC); value=ts==null?null:ts.toInstant().toString(); break;
                            default: value=r.getString(f[1]);
                        }
                        if(!r.wasNull()) row.put(f[0],value);
                    }
                    if(table.equals("conversations") && !row.containsKey("offerId")) row.put("offerId","");
                    if(table.equals("listings")) row.put("images",new ArrayList<String>());
                    rows.add(row);
                }
            }
            data.put(table,rows);
        }
        Map<String,Map<String,Object>> listings=index(rows(data,"listings"));
        try(Statement s=transaction.createStatement(); ResultSet r=s.executeQuery("SELECT listing_id,image_url FROM listing_images ORDER BY listing_id,position")) {
            while(r.next()) images(listings.get(r.getString(1))).add(r.getString(2));
        }
        for(String table:TABLES.keySet()) { Map<String,String> originals=new LinkedHashMap<>(); for(Map<String,Object> row:rows(data,table)) originals.put((String)row.get("id"),Json.stringify(row)); baseline.put(table,originals); }
        return data;
    }
    public void save(Map<String,Object> data) throws SQLException {
        try(PreparedStatement p=transaction.prepareStatement("INSERT INTO app_state(id,schema_version,demo,demo_chat_version) VALUES(1,?,?,?) ON CONFLICT (id) DO UPDATE SET schema_version=EXCLUDED.schema_version,demo=EXCLUDED.demo,demo_chat_version=EXCLUDED.demo_chat_version")) {
            p.setInt(1,((Number)data.get("schema")).intValue()); p.setBoolean(2,Boolean.TRUE.equals(data.get("demo"))); p.setInt(3,((Number)data.getOrDefault("demoChatVersion",0)).intValue()); p.executeUpdate();
        }
        // Parent rows before child rows. Prepared statements bind every data value.
        for(Map.Entry<String,String> entry:TABLES.entrySet()) {
            String table=entry.getKey(); String[][] fields=fields(entry.getValue());
            String columns=Arrays.stream(fields).map(f->f[1]).collect(Collectors.joining(","));
            String placeholders=Arrays.stream(fields).map(f->"?").collect(Collectors.joining(","));
            String updates=Arrays.stream(fields).skip(1).map(f->f[1]+"=EXCLUDED."+f[1]).collect(Collectors.joining(","));
            try(PreparedStatement p=transaction.prepareStatement("INSERT INTO "+table+" ("+columns+") VALUES ("+placeholders+") ON CONFLICT (id) DO UPDATE SET "+updates)) {
                for(Map<String,Object> row:rows(data,table)) {
                    if(Json.stringify(row).equals(baseline.getOrDefault(table,Collections.emptyMap()).get(row.get("id")))) continue;
                    for(int i=0;i<fields.length;i++) {
                        String[] f=fields[i]; Object value=row.get(f[0]);
                        if(f[0].equals("offerId") && "".equals(value)) value=null;
                        if(value==null) p.setNull(i+1,f[2].equals("t")?Types.TIMESTAMP:f[2].equals("n")?Types.BIGINT:f[2].equals("b")?Types.BOOLEAN:Types.VARCHAR);
                        else if(f[2].equals("n")) p.setLong(i+1,((Number)value).longValue());
                        else if(f[2].equals("b")) p.setBoolean(i+1,Boolean.TRUE.equals(value));
                        else if(f[2].equals("t")) p.setTimestamp(i+1,Timestamp.from(Instant.parse(value.toString())),UTC);
                        else p.setString(i+1,value.toString());
                    }
                    p.executeUpdate();
                    if(table.equals("listings")) saveImages(row);
                }
            }
        }
        // Only remove rows explicitly removed by the application (currently favorites).
        List<String> reverse=new ArrayList<>(TABLES.keySet()); Collections.reverse(reverse);
        for(String table:reverse) {
            Set<String> remaining=index(rows(data,table)).keySet();
            try(PreparedStatement p=transaction.prepareStatement("DELETE FROM "+table+" WHERE id=?")) {
                for(String id:baseline.getOrDefault(table,Collections.emptyMap()).keySet()) if(!remaining.contains(id)) { p.setString(1,id); p.executeUpdate(); }
            }
        }
    }
    private void saveImages(Map<String,Object> row) throws SQLException {
        try(PreparedStatement p=transaction.prepareStatement("DELETE FROM listing_images WHERE listing_id=?")) { p.setString(1,row.get("id").toString()); p.executeUpdate(); }
        try(PreparedStatement p=transaction.prepareStatement("INSERT INTO listing_images(listing_id,position,image_url) VALUES(?,?,?)")) {
            int position=0; for(String image:images(row)) { p.setString(1,row.get("id").toString()); p.setInt(2,position++); p.setString(3,image); p.addBatch(); } p.executeBatch();
        }
    }
    public void commit() throws SQLException { try { transaction.commit(); } finally { transaction.close(); transaction=null; baseline=null; } }
    public void rollback() { if(transaction!=null) { try { transaction.rollback(); } catch(SQLException ignored) {} try { transaction.close(); } catch(SQLException ignored) {} transaction=null; baseline=null; } }
    public String description() { return "PostgreSQL (cấu hình: "+System.getenv().getOrDefault("DB_CONFIG",DatabaseConfig.DEFAULT_FILE)+")"; }
    private static String[][] fields(String s) { return Arrays.stream(s.split(",")).map(f->f.split(":")).toArray(String[][]::new); }
    private static Map<String,Map<String,Object>> index(List<Map<String,Object>> rows) { Map<String,Map<String,Object>> result=new LinkedHashMap<>(); for(Map<String,Object> row:rows) result.put(row.get("id").toString(),row); return result; }
    @SuppressWarnings("unchecked") private static List<Map<String,Object>> rows(Map<String,Object> data,String key) { return (List<Map<String,Object>>)data.get(key); }
    @SuppressWarnings("unchecked") private static List<String> images(Map<String,Object> row) { return (List<String>)row.get("images"); }
}
