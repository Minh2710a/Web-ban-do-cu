# Database: MariaDB và JSON

Backend mặc định dùng MariaDB qua JDBC; đặt `STORE=json` để chạy bằng file JSON. Các lệnh trong tài liệu này chạy từ thư mục `vong-moi-java`. Xem [hướng dẫn dự án](../README.md) để chạy bằng Maven, IDE hoặc JAR.

## File nguồn và dữ liệu cục bộ

| Đường dẫn trong `database/` | Vai trò | Đưa lên Git |
|---|---|---|
| `schema.sql` | Schema các bảng MariaDB | Có |
| `config/database.example.properties` | Mẫu cấu hình JDBC, không chứa mật khẩu thật | Có |
| `config/*.local.properties` | Cấu hình kết nối và mật khẩu trên từng máy | Không |
| `json/`, `json-*/` | Kho dữ liệu JSON cục bộ | Không |
| `test-data/` | Dữ liệu JSON của bộ kiểm thử cũ | Không |
| `runtime/` | Dữ liệu vật lý, cấu hình instance và log MariaDB riêng | Không |
| `backups/` | Bản sao lưu cục bộ | Không |

Tất cả quy tắc nằm trong [`.gitignore` duy nhất ở gốc repository](../../.gitignore). Bản clone mới không chứa dữ liệu, runtime hay mật khẩu cục bộ. `.gitignore` chỉ áp dụng cho Git, không tự lọc file khi nén ZIP.

## Chạy JSON khi chưa cài MariaDB

```powershell
$env:STORE = 'json'
$env:VONGMOI_DATA = 'database/json-local'
mvn -f backend/pom.xml spring-boot:run
```

Mở **http://localhost:8080**. Ứng dụng tự tạo `store.json` trong thư mục trên và seed dữ liệu khi chưa có file. `DEMO_MODE=true` là mặc định. Kho JSON được giữ qua các lần restart; không cần tải file dữ liệu từ GitHub.

## Thiết lập MariaDB có sẵn trên máy

1. Cài JDK 11, Maven 3.6.3 trở lên và khởi động MariaDB. Connector/J được Maven tải từ dependency trong `backend/pom.xml`.
2. Tạo `database/config/mariadb-admin.local.properties` với `url`, `user`, `password` của tài khoản quản trị có quyền tạo database và tài khoản ứng dụng. Ví dụ cấu trúc file cho dịch vụ local ở cổng 3306:

   ```properties
   url=jdbc:mariadb://127.0.0.1:3306/?connectTimeout=5000
   user=root
   password=REPLACE_WITH_LOCAL_ADMIN_PASSWORD
   ```

3. Trên Windows, chạy `.\scripts\setup-db.bat`. Trên Linux/macOS, dùng công cụ Java tương đương:

   ```sh
   mvn -f backend/pom.xml package
   java -Dfile.encoding=UTF-8 -Dloader.main=vn.vongmoi.tools.DbSetup -cp backend/target/vong-moi.jar org.springframework.boot.loader.PropertiesLauncher
   ```

4. Công cụ tạo schema từ `database/schema.sql` cho `vong_moi` và `vong_moi_test`, tạo tài khoản ứng dụng với mật khẩu ngẫu nhiên và lưu hai file `database.local.properties`, `database-test.local.properties`. Sau đó chạy:

   ```powershell
   $env:STORE = 'mariadb'
   mvn -f backend/pom.xml spring-boot:run
   ```

Tài khoản `vong_moi_app@localhost` và `vong_moi_test@localhost` chỉ có SELECT/INSERT/UPDATE/DELETE trên database tương ứng. Backend không tự tạo schema và không cần quyền root để chạy website. Công cụ setup hướng tới MariaDB local, với các tên database/tài khoản cố định ở trên.

Không chép file cấu hình mẫu thành `database.local.properties` trước khi dùng setup để tạo tài khoản mới: setup tự sinh mật khẩu và file này. Nếu đã có schema và tài khoản JDBC do bạn quản lý, có thể chép `config/database.example.properties`, thay thông tin kết nối thật và bỏ qua công cụ setup. Nếu tài khoản do setup tạo đã tồn tại nhưng mất file mật khẩu, cần khôi phục file; công cụ không tự đặt lại mật khẩu tài khoản cũ.

`DB_CONFIG` chọn file kết nối của ứng dụng; `DB_URL`, `DB_USER`, `DB_PASSWORD` ghi đè giá trị trong file. Công cụ setup có bộ biến riêng: `DB_ADMIN_CONFIG`, `DB_ADMIN_URL`, `DB_ADMIN_USER`, `DB_ADMIN_PASSWORD`. Không đặt mật khẩu trong tham số dòng lệnh hoặc commit cấu hình cục bộ.

## Instance MariaDB riêng trên Windows

Các script demo quản lý instance ở **127.0.0.1:3307**, dữ liệu tại `database/runtime/data/`; không quản lý dịch vụ ở cổng 3306. `DbLocal` mặc định tìm executable `C:/Program Files/MariaDB 11.4/bin/mariadbd.exe`. Nếu cài ở nơi khác, đặt `MARIADB_BIN` thành đường dẫn đầy đủ đến `mariadbd.exe`.

Trên máy mới, cần khởi tạo instance trước khi dùng `start-demo.bat`:

1. Dùng `mariadb-install-db.exe --datadir=<đường-dẫn-tuyệt-đối>/database/runtime/data --port=3307` để tạo thư mục dữ liệu và `my.ini`.
2. Khởi động `mariadbd.exe` với `--defaults-file=<đường-dẫn-tuyệt-đối>/database/runtime/data/my.ini`, `--bind-address=127.0.0.1` và `--port=3307`.
3. Chạy `.\scripts\setup-db.bat --bootstrap-local`. Với instance mới dùng root chưa có mật khẩu, công cụ dùng cấu hình mặc định cổng 3307. Nếu đã đặt mật khẩu, cung cấp qua `DB_ADMIN_PASSWORD`.

Bootstrap kiểm tra đúng cổng/thư mục dữ liệu. Nếu chưa có file cấu hình quản trị, công cụ đặt mật khẩu root ngẫu nhiên rồi lưu vào `database/config/mariadb-admin.local.properties`. Không dùng bootstrap cho dịch vụ MariaDB có sẵn. Giữ các file cấu hình và thư mục runtime để tiếp tục dùng database; không sao chép thư mục dữ liệu khi server đang chạy.

## Mở demo

Sau khi thiết lập instance riêng ở trên, chạy **`.\scripts\start-demo.bat`**, rồi mở **http://localhost:8082/#messages**. Script đóng gói JAR, khởi động MariaDB riêng nếu chưa chạy và chạy Spring Boot với `STORE=mariadb`, `DEMO_MODE=true`. Cổng web mặc định là 8082; biến `PORT` đã đặt sẽ ghi đè cổng này. Script không tự cài hoặc khởi tạo instance MariaDB.

| Người dùng | Email | Mật khẩu | Sản phẩm tiêu biểu |
|---|---|---|---|
| Người mua / chủ balo | `demo@vongmoi.vn` | `Demo@123` | Balo canvas |
| Minh Anh | `minh@vongmoi.vn` | `Demo@123` | Máy ảnh, xe đạp, sách |
| Linh Nguyễn | `linh@vongmoi.vn` | `Demo@123` | Ghế, đèn, cây, ly gốm |
| Hoàng Nam | `nam@vongmoi.vn` | `Demo@123` | Tai nghe, giày, bàn phím |
| Quản trị viên | `admin@vongmoi.vn` | `Admin@123` | Quản lý cộng đồng |

Các tài khoản demo được tạo bởi `DataSeeder`, áp dụng cho cả JSON và MariaDB. Dữ liệu mới có **4 hội thoại, 16 tin nhắn minh họa**: người mua–Minh Anh về máy ảnh; người mua–Linh về ghế; người mua–Nam về tai nghe; Minh Anh–chủ balo. Dữ liệu cũ có thể khác nếu sản phẩm đã đổi trạng thái hoặc đã có hội thoại tương ứng.

Để demo chat hai chiều:

1. Trình duyệt thường: đăng nhập `demo@vongmoi.vn`, chọn hội thoại Minh Anh.
2. Cửa sổ ẩn danh hoặc trình duyệt khác: đăng nhập `minh@vongmoi.vn`, mở cùng hội thoại.
3. Gửi tin từ một bên; bên kia nhận khi polling chạy (chu kỳ khoảng 5 giây).
4. Thử Linh hoặc Nam để minh họa các người bán khác. Hộp đăng nhập có nút riêng cho từng tài khoản.

Hai tab thường của cùng trình duyệt chia sẻ cookie, vì vậy không dùng chúng để giữ hai tài khoản khác nhau. Nội dung mẫu chỉ dùng khởi tạo; sau đó tin nhắn do người đang đăng nhập gửi, không có bot tự trả lời.

## Bảng và giao dịch

`app_state`, `users`, `listings`, `listing_images`, `conversations`, `messages`, `favorites`, `reviews`, `reports`.

Các bảng dùng InnoDB và `utf8mb4`, có khóa ngoại, unique constraint, kiểm tra giá/độ mới/điểm đánh giá và index theo hội thoại/thời gian. Backend Java kết nối bằng JDBC. Mỗi request đọc từ database; thao tác ghi chạy trong transaction và khóa hàng `app_state` để phối hợp các tiến trình ứng dụng. Dữ liệu được ánh xạ sang từng cột, không lưu cả ứng dụng trong một cột JSON.

Để giữ tương thích với bản đầu, backend hiện tải các bảng vào mô hình dữ liệu trong bộ nhớ trong phạm vi request. Phù hợp demo/đồ án nhỏ; khi tăng dữ liệu cần thêm truy vấn theo trang và truy vấn theo từng hội thoại.

Sau khi có schema, lần khởi động đầu tiên tự nhập `database/json/store.json` (hoặc `store.json` trong `VONGMOI_DATA`) nếu database chưa có dữ liệu ứng dụng và file tồn tại. Không có file thì khởi tạo theo `DEMO_MODE`; bản clone mới vẫn có dữ liệu demo mà không cần mang theo JSON. File JSON gốc được giữ nguyên. Các lần sau chỉ dùng MariaDB, không ghi trở lại JSON. `IMPORT_JSON=false` bỏ bước nhập này. Việc seed hội thoại có version và không lặp lại sau mỗi lần restart. Hai tiến trình lần đầu không nên cùng khởi tạo một database trống.

## Các lệnh

```powershell
# Khởi động database riêng và website ở 8082
.\scripts\start-demo.bat

# Đóng gói Spring Boot JAR và kiểm tra database
mvn -f backend/pom.xml package
java '-Dfile.encoding=UTF-8' '-Dloader.main=vn.vongmoi.tools.DbCheck' -cp backend/target/vong-moi.jar org.springframework.boot.loader.PropertiesLauncher

# Dừng database riêng; hãy dừng web Java bằng Ctrl+C trước
.\scripts\stop-database.bat

# Khởi động database riêng, không chạy web
java '-Dfile.encoding=UTF-8' '-Dloader.main=vn.vongmoi.tools.DbLocal' -cp backend/target/vong-moi.jar org.springframework.boot.loader.PropertiesLauncher start
```

`scripts/run.bat` và `scripts/run.sh` chỉ chạy Spring Boot, không tự khởi động server MariaDB. `DbLocal` kiểm tra cổng, tên database và thư mục dữ liệu trước khi quản lý instance riêng. Với MariaDB ở cổng 3306, khởi động/dừng bằng công cụ quản lý dịch vụ của máy.

Các ví dụ dùng kết nối loopback. Khi chuyển sang máy chủ ở xa, cấu hình tài khoản và TLS xác minh chứng chỉ phù hợp; không dùng cấu hình local nguyên trạng.

## Kiểm thử MariaDB

Cần Node.js 24 và database `vong_moi_test` mới/chưa bị thay đổi bởi lần test trước. Các bài test ghi dữ liệu và giả định dữ liệu demo ban đầu. Bảo đảm `DB_URL`, `DB_USER`, `DB_PASSWORD` không ghi đè file cấu hình test. Trong cửa sổ riêng:

```powershell
$env:STORE = 'mariadb'
$env:DEMO_MODE = 'true'
$env:DB_CONFIG = 'database/config/database-test.local.properties'
$env:PORT = '8081'
$env:IMPORT_JSON = 'false'
.\scripts\run.bat
```

Trong cửa sổ khác:

```powershell
node --test --test-isolation=none tests/api.test.mjs
node --test --test-isolation=none tests/demo-chat.test.mjs
```

Khởi động lại backend test với cùng database, sau đó:

```powershell
node tests/persistence-check.mjs
```

Các lệnh trên gửi HTTP đến cổng 8081; riêng bộ chat và persistence cố định địa chỉ này. Database test tách riêng khỏi `vong_moi`. Để tự chạy trọn bộ với kho JSON mới, dùng `node tests/run-tests.mjs`; runner đóng gói JAR, chạy/dừng backend và kiểm tra dữ liệu sau restart. Dữ liệu và log của runner nằm trong `backend/target/test-runs/`, được `.gitignore` gốc bỏ qua.

## Tài liệu gốc

- [MariaDB Connector/J](https://mariadb.com/docs/connectors/mariadb-connector-j/about-mariadb-connector-j)
- [Khởi tạo instance MariaDB trên Windows](https://mariadb.com/docs/server/server-management/install-and-upgrade-mariadb/installing-mariadb/installing-system-tables-mariadb-install-db/mariadb-install-db-exe)
- [TLS với Connector/J](https://mariadb.com/docs/connectors/mariadb-connector-j/using-tls-ssl-with-mariadb-java-connector)
