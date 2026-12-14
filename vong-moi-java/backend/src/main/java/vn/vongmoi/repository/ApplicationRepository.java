package vn.vongmoi.repository;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import javax.annotation.PostConstruct;
import org.springframework.stereotype.Repository;
import vn.vongmoi.config.AppConfig;
import vn.vongmoi.util.Json;
import static vn.vongmoi.config.AppConfig.env;
import static vn.vongmoi.model.ApiError.error;
import static vn.vongmoi.util.Values.*;

/** Owns persistence and the transaction boundary for each application operation. */
@Repository
public final class ApplicationRepository {
    private final Path file;
    private final boolean demo;
    private Map<String,Object> data;
    private PostgresStore database;
    private boolean dirty;

    public ApplicationRepository(AppConfig config) {
        file = config.dataFile;
        demo = config.demo;
    }

    @FunctionalInterface
    public interface Operation {
        Object run() throws Exception;
    }

    public String description() {
        return database == null ? file.toString() : database.description();
    }

    public void changed() {
        dirty = true;
    }
    public synchronized Object transaction(boolean write, Operation operation) throws Exception {
        if(database!=null) {
            dirty=false;
            try {
                database.begin(write);
                data=database.load();
                if(data==null) throw new IOException("Database chưa được khởi tạo");
                Object response=operation.run();
                if(dirty) database.save(data);
                database.commit();
                return response;
            } catch(Exception e) {
                database.rollback();
                throw e;
            }
        }
        dirty=false;
        String before=write?Json.stringify(data):null;
        try {
            Object response=operation.run();
            if(dirty) save();
            return response;
        }
        catch(Exception e) {
            if(before!=null) data=object(Json.parse(before));
            throw e;
        }
    }
    @PostConstruct
    public void initialize() throws Exception {
        String store = env("STORE", "postgresql");
        if (!store.equals("postgresql") && !store.equals("json")) throw new IllegalArgumentException("STORE must be postgresql or json");
        if(store.equals("postgresql")) {
            database=new PostgresStore();
            try {
                database.begin(true);
                data=database.load();
                if(data==null) {
                    if(Boolean.parseBoolean(env("IMPORT_JSON","true")) && Files.exists(file)) {
                        data=object(Json.parse(Files.readString(file)));
                        if(number(data,"schema")!=1) throw new IOException("Phiên bản dữ liệu JSON không hỗ trợ");
                        if(!demo && !Boolean.FALSE.equals(data.get("demo"))) throw new IOException("Không nhập dữ liệu demo vào production");
                        if(demo && Boolean.FALSE.equals(data.get("demo"))) throw new IOException("Không nhập dữ liệu production vào chế độ demo");
                        if(!data.containsKey("demo")) data.put("demo",demo);
                        System.out.println("Nhập dữ liệu JSON hiện có vào PostgreSQL; giữ nguyên file nguồn.");
                    } else data=new DataSeeder(null,demo).initializeData();
                    if(demo) new DataSeeder(data,demo).seedDemoChats();
                    database.save(data);
                } else {
                    if(number(data,"schema")!=1) throw new IOException("Phiên bản database không hỗ trợ");
                    if(!demo && !Boolean.FALSE.equals(data.get("demo"))) throw new IOException("Không sử dụng database demo trong production");
                    if(demo && Boolean.FALSE.equals(data.get("demo"))) throw new IOException("Database production yêu cầu DEMO_MODE=false; không thêm dữ liệu mẫu");
                    if(demo && new DataSeeder(data,demo).seedDemoChats()) database.save(data);
                }
                database.commit();
                return;
            } catch(Exception e) {
                database.rollback();
                throw e;
            }
        }
        if(Files.exists(file)) {
            data=object(Json.parse(Files.readString(file)));
            if(number(data,"schema")!=1) throw new IOException("Phiên bản dữ liệu không hỗ trợ");
            if(!demo && !Boolean.FALSE.equals(data.get("demo"))) throw new IOException("Không sử dụng dữ liệu demo trong production. Chọn VONGMOI_DATA mới.");
            if(demo && new DataSeeder(data,demo).seedDemoChats()) save();
            return;
        }
        data=new DataSeeder(null,demo).initializeData();
        if(demo) new DataSeeder(data,demo).seedDemoChats();
        save();
    }
    private void save() throws IOException {
        Files.createDirectories(file.getParent());
        Path tmp=file.resolveSibling("store.tmp");
        Files.writeString(tmp,Json.stringify(data),StandardCharsets.UTF_8,StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING);
        try {
            Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
        } catch(AtomicMoveNotSupportedException e) {
            Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);
        }
    }
    @SuppressWarnings("unchecked")
    public List<Map<String,Object>> rows(String table) {
        return (List<Map<String,Object>>)data.get(table);
    }
    public Map<String,Object> find(String table,String id) {
        return rows(table).stream().filter(v->str(v,"id").equals(id)).findFirst().orElseThrow(()->error(404,"Không tìm thấy dữ liệu"));
    }
}
