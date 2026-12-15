# PostgreSQL, DBeaver và Liquibase

Backend dùng PostgreSQL qua JDBC. DBeaver là ứng dụng để xem/sửa dữ liệu; Liquibase quản lý phiên bản cấu trúc bảng. PostgreSQL 12+ hỗ trợ schema này; cấu hình local đã kiểm tra với PostgreSQL 18 và Java 11.

## Thiết lập local trên Windows

Cài PostgreSQL, JDK 11 và Maven. Chạy từ thư mục `vong-moi-java`:

```powershell
# Nếu PostgreSQL nằm ở nơi khác, đặt đường dẫn thư mục bin:
$env:POSTGRES_BIN = 'C:/Program Files/PostgreSQL/18/bin'
.\scripts\setup-db.bat --bootstrap-local
$env:PORT = '8082'
.\scripts\start-demo.bat
```

Chỉ cần setup lần đầu; máy đã có cluster và file cấu hình thì chạy `start-demo.bat`. Script demo build JAR, khởi động database rồi chạy website; giữ terminal mở. DBeaver không cần chạy cùng website.

Setup tạo cluster riêng tại `database/runtime/postgresql-data`, chỉ lắng nghe `127.0.0.1:5434`, dùng xác thực SCRAM và sinh mật khẩu ngẫu nhiên ban đầu. Không chỉnh sửa các instance PostgreSQL khác ở 5432 hoặc 5433. Setup tạo database `vong_moi`, `vong_moi_test`, các role riêng không có quyền superuser/CREATEDB/CREATEROLE, rồi áp dụng Liquibase.

Cấu hình ứng dụng nằm tại `database/config/postgresql.local.properties`; cấu hình test tại `postgresql-test.local.properties`. Mật khẩu quản trị cluster local nằm trong `postgresql-local-admin.local.properties`; setup dùng `postgresql-admin.local.properties`. Các file này và runtime được Git bỏ qua. Giữ chúng để dùng lại; setup không tự đặt lại mật khẩu role đã tồn tại.

Demo chạy tại **http://localhost:8082**. Tài khoản ứng dụng demo: `demo@vongmoi.vn` / `Demo@123`, admin: `admin@vongmoi.vn` / `Admin@123`. Đây là tài khoản website, khác với tài khoản kết nối PostgreSQL.

## Khởi động riêng database sau khi khởi động lại máy

Cluster dự án chạy bằng `pg_ctl`, không được đăng ký làm Windows service và không tự chạy sau khi khởi động lại máy. Mở DBeaver không khởi động PostgreSQL. Nếu cần cả website, chạy `scripts/start-demo.bat`; nếu chỉ cần database, chạy từ `vong-moi-java`:

```powershell
mvn -f backend/pom.xml package
java '-Dloader.main=vn.vongmoi.tools.DbLocal' -cp backend/target/vong-moi.jar org.springframework.boot.loader.PropertiesLauncher start
```

Khi đã có JAR mới nhất, có thể bỏ qua lệnh Maven. Kiểm tra đúng cluster và tài khoản ứng dụng:

```powershell
java '-Dloader.main=vn.vongmoi.tools.DbLocal' -cp backend/target/vong-moi.jar org.springframework.boot.loader.PropertiesLauncher status
java '-Dloader.main=vn.vongmoi.tools.DbCheck' -cp backend/target/vong-moi.jar org.springframework.boot.loader.PropertiesLauncher
```

`status` xác minh cổng 5434 và thư mục dữ liệu của dự án. `DbCheck` kiểm tra đăng nhập, schema đã được setup/migrate và quyền tài khoản. Các lệnh này không đăng ký service tự khởi động và không đổi mật khẩu.

Nếu còn cấu hình từ bản dùng cổng 5433, dừng ứng dụng và cluster dự án bằng phiên bản cũ trước khi đổi cổng. Cập nhật cổng trong các file `postgresql.local.properties`, `postgresql-test.local.properties`, `postgresql-local-admin.local.properties` và `postgresql-admin.local.properties` tại `database/config/` **khi chúng trỏ tới cluster dự án**; cập nhật DBeaver, build lại JAR rồi khởi động lại bằng `start-demo.bat`. Giữ nguyên cấu hình của các server riêng khác. `DB_URL` và `DB_ADMIN_URL`, nếu đã đặt, cũng cần trỏ tới đúng instance.

## Kết nối DBeaver

1. Chọn **Database → New Database Connection → PostgreSQL** (không chọn **PostgreSQL (Old)** cho cluster hiện tại).
2. Điền host `127.0.0.1`, port `5434`, database `vong_moi`, username `vong_moi_app`.
3. Lấy giá trị `password` từ `database/config/postgresql.local.properties` trên máy của bạn.
4. Chọn **Test Connection**, rồi **Finish**. Cho phép tải JDBC driver chính thức nếu DBeaver yêu cầu.
5. Mở **Databases → vong_moi → Schemas → public → Tables → users → Data**.

Nếu dùng PostgreSQL có sẵn, lấy host/port/database/user từ cấu hình thực tế thay cho các giá trị local ở trên. Có thể chạy truy vấn sau trong SQL Editor:

```sql
SELECT id, name, email, role, verified, blocked, created_at
FROM public.users
ORDER BY created_at;
```

Sửa tên, trạng thái xác thực/chặn trong Data Editor rồi Save/Commit. Mật khẩu website được băm PBKDF2; tạo tài khoản qua luồng đăng ký, không nhập mật khẩu dạng văn bản vào `password_hash`. Các bảng có khóa ngoại nên xóa user có dữ liệu liên quan sẽ bị từ chối.

## Mật khẩu kết nối local

Giá trị `password=` trong `config/postgresql.local.properties` là **mật khẩu thật dạng văn bản**, không phải mật khẩu đã mã hóa. Chuỗi dài do setup tạo là mật khẩu ngẫu nhiên, có thể copy trực tiếp vào DBeaver. Nếu file có comment `Actual password`, comment phải khớp với giá trị `password=`; backend chỉ đọc thuộc tính `password`, không đọc comment.

Mật khẩu của `vong_moi_app` trên máy đã cấu hình có thể được đổi thành chuỗi dễ nhớ. Nó không phải mật khẩu mặc định của bản clone mới; đọc file local trên đúng máy để lấy giá trị hiện tại. File test và các file admin dùng tài khoản/mật khẩu riêng, không đổi theo mật khẩu ứng dụng.

Để đổi mật khẩu kết nối, trong SQL Editor của DBeaver đang kết nối bằng `vong_moi_app`, chạy (thay placeholder bằng mật khẩu mới):

```sql
ALTER ROLE vong_moi_app WITH PASSWORD 'YOUR_NEW_LOCAL_PASSWORD';
```

Sau đó cập nhật `password=` và comment tương ứng trong `config/postgresql.local.properties`, cập nhật mật khẩu kết nối DBeaver rồi reconnect, và restart backend. Chỉ sửa file properties không đổi mật khẩu trên PostgreSQL. Nếu đã đặt `DB_PASSWORD`, cần cập nhật hoặc xóa biến đó vì nó ghi đè file. Không dùng mật khẩu website `Demo@123` thay cho mật khẩu DB.

## Dùng PostgreSQL server có sẵn

Tạo `database/config/postgresql-admin.local.properties` dựa trên mẫu:

```properties
url=jdbc:postgresql://127.0.0.1:5432/postgres?connectTimeout=5&socketTimeout=30
user=postgres
password=YOUR_LOCAL_ADMIN_PASSWORD
```

Chạy `.\scripts\setup-db.bat` **không có** `--bootstrap-local`. Công cụ tạo hai database/role cố định ở trên, từ chối sửa database thuộc owner khác. Hoặc tự tạo database và role sở hữu database qua DBeaver, sao chép `config/database.example.properties` thành `config/postgresql.local.properties` rồi điền thông tin.

Role local sở hữu database để chạy migrations. Khi dùng role runtime chỉ có quyền DML, áp dụng migrations bằng role sở hữu schema trước, rồi đặt `LIQUIBASE_ENABLED=false` cho runtime.

## Liquibase: sửa schema có lịch sử

Dependency `org.liquibase:liquibase-core` lấy phiên bản 4.9.1 từ Spring Boot 2.7.18, phù hợp Java 11. JDBC dùng `org.postgresql:postgresql`. Changelog được đóng gói trong JAR:

- `backend/src/main/resources/db/changelog/db.changelog-master.xml`
- `backend/src/main/resources/db/changelog/changes/001-initial-schema.sql`

Mỗi lần khởi động PostgreSQL store, Liquibase chạy **trước** khi repository đọc/seed dữ liệu. Chế độ `STORE=json` không kết nối DB hoặc chạy Liquibase. Bảng `databasechangelog` và `databasechangeloglock` lưu lịch sử và điều phối migration.

Để thêm cột mới, tạo file mới, ví dụ `changes/002-user-phone.sql`:

```sql
--liquibase formatted sql
--changeset vongmoi:002-user-phone dbms:postgresql
ALTER TABLE users ADD COLUMN phone VARCHAR(30);
--rollback ALTER TABLE users DROP COLUMN phone;
```

Thêm `<include file="changes/002-user-phone.sql" relativeToChangelogFile="true"/>` vào master, rồi chạy:

```powershell
mvn -f backend/pom.xml package
java '-Dfile.encoding=UTF-8' '-Dloader.main=vn.vongmoi.tools.DbMigrate' -cp backend/target/vong-moi.jar org.springframework.boot.loader.PropertiesLauncher
```

Hoặc restart ứng dụng sau khi build. Không sửa changeset đã chạy, không chạy trực tiếp DDL trong DBeaver nếu muốn Liquibase theo dõi thay đổi. Refresh bảng trong DBeaver sau migration. Ví dụ phone chỉ minh họa, chưa được áp dụng; cần sửa API/model nếu muốn website sử dụng cột mới. Initial schema không có rollback tự động vì xóa bảng sẽ mất dữ liệu.

## Cấu hình và dữ liệu hiện có

| Biến | Ý nghĩa |
|---|---|
| `STORE` | `postgresql` (mặc định) hoặc `json`; giá trị khác bị từ chối |
| `DB_CONFIG` | Mặc định `database/config/postgresql.local.properties` |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Ghi đè từng giá trị của file kết nối |
| `LIQUIBASE_ENABLED` | `true` mặc định; đặt `false` chỉ khi đã áp dụng migration |
| `DB_ADMIN_CONFIG`, `DB_ADMIN_URL`, `DB_ADMIN_USER`, `DB_ADMIN_PASSWORD` | Cấu hình riêng cho công cụ setup |
| `POSTGRES_BIN` | Thư mục chứa initdb/pg_ctl; mặc định PostgreSQL 18 trên Windows |
| `IMPORT_JSON` | `true` mặc định: nhập store.json khi DB chưa có dữ liệu ứng dụng |
| `VONGMOI_DATA` | `database/json`; nguồn JSON nhập ban đầu, hoặc nơi lưu khi STORE=json |

Schema gồm `users` và các bảng liên quan `app_state`, `listings`, `listing_images`, `conversations`, `messages`, `favorites`, `reviews`, `reports`. Có FK, check constraint, index và unique email không phân biệt chữ hoa/thường. Mỗi thao tác ghi khóa bảng điều phối `app_state` trong transaction; đọc dùng snapshot REPEATABLE READ. Ngày giờ dùng TIMESTAMPTZ.

JSON hiện có có thể được nhập một lần khi PostgreSQL chưa có dữ liệu ứng dụng. Dùng `IMPORT_JSON=false` để bỏ qua dữ liệu JSON và khởi tạo dữ liệu demo mới khi `DEMO_MODE=true` và database trống. Đặt biến này không xóa hoặc thay thế dữ liệu PostgreSQL đã có.

## Chạy thử website và kiểm tra dữ liệu

Từ `vong-moi-java`, chạy `.\scripts\start-demo.bat`, mở **http://localhost:8082** (hoặc cổng `PORT` đã đặt):

1. Đăng nhập `demo@vongmoi.vn` / `Demo@123`, kiểm tra danh sách sản phẩm và gửi một tin nhắn trong hội thoại mẫu.
2. Đăng ký một tài khoản mới; ở chế độ demo chưa có SMTP, dùng mã xác thực thử nghiệm được trả về để hoàn tất đăng ký.
3. Refresh bảng `public.users` và `public.messages` trong DBeaver để thấy dữ liệu mới.
4. Dừng website bằng Ctrl+C rồi chạy lại `start-demo.bat`; đăng nhập lại và kiểm tra tài khoản/tin nhắn vẫn còn. Phiên đăng nhập ở bộ nhớ nên cần đăng nhập lại sau restart.

Kiểm tra kết nối và số hàng bằng công cụ chỉ đọc:

```powershell
mvn -f backend/pom.xml package
java '-Dloader.main=vn.vongmoi.tools.DbCheck' -cp backend/target/vong-moi.jar org.springframework.boot.loader.PropertiesLauncher
```

Công cụ in tên database, cổng, số hàng và kết quả `PASS`; không in mật khẩu hoặc nội dung tài khoản.

## Kiểm thử tự động

Cần Node.js 24, cấu hình admin từ setup và PostgreSQL đang chạy. Mở terminal thứ hai trong `vong-moi-java`, giữ cổng **8081** trống:

```powershell
node tests/run-tests.mjs --postgres
```

Runner tạo database/role mới tên `vong_moi_test_<id>`, áp dụng Liquibase, chạy website test, kiểm tra 11 nhóm API, 2 nhóm chat, restart và kiểm tra persistence. Không ghi vào `vong_moi`; dừng website demo bằng Ctrl+C trước khi chạy test để Maven có thể build lại JAR; PostgreSQL vẫn chạy. Thành công kết thúc bằng `PASS: monolith regression suites and persistence after restart.` Website test được dừng tự động; cấu hình/log nằm trong `backend/target/test-runs/`, database test được giữ lại. `mvn clean` chỉ xóa các file build/test cục bộ, không xóa database PostgreSQL.

Để kiểm thử chế độ JSON không cần database:

```powershell
node tests/run-tests.mjs
```

## Dừng và xử lý lỗi kết nối

Dừng website bằng **Ctrl+C** trước, sau đó dừng cluster local nếu muốn:

```powershell
.\scripts\stop-database.bat
```

Script stop chỉ quản lý cluster dự án ở 5434. Không dừng database khi runner đang kiểm thử.

| Lỗi | Cách kiểm tra |
|---|---|
| Không tìm thấy `java`, `mvn`, `initdb` hoặc `pg_ctl` | Kiểm tra PATH của Java/Maven; đặt `POSTGRES_BIN` tới thư mục PostgreSQL `bin` đã cài |
| Chưa khởi tạo instance hoặc thiếu file cấu hình | Máy mới: chạy `setup-db.bat --bootstrap-local`; nếu đã có role mà mất mật khẩu, khôi phục file local |
| Connection refused ở 5434 | Chưa kết nối được tới server; kiểm tra cluster đã chạy, nhất là sau khi khởi động lại máy. Chạy `start-demo.bat` hoặc lệnh `DbLocal start` ở trên; dùng đúng cổng 5434 |
| Password authentication failed | Đã kết nối tới một server nhưng đăng nhập bị từ chối. Kiểm tra đúng host/cổng/instance trước, rồi đối chiếu role, `password=` và mật khẩu đã đặt trên PostgreSQL; cập nhật DBeaver và restart backend |
| Port 5434 is already in use / not this project's cluster | Dùng `DbLocal status` để kiểm tra; công cụ từ chối quản lý instance khác. Không đổi mật khẩu trên server khác để sửa kết nối vào cluster dự án |
| Kết nối nhầm database hoặc dùng mật khẩu cũ | Kiểm tra các biến `DB_URL`, `DB_USER`, `DB_PASSWORD` ghi đè file |
| Cổng web đã được dùng | Demo dùng 8082; test cần 8081 trống. Dừng website test cũ trước khi chạy runner |

Để dùng lại file cấu hình trong terminal hiện tại, xóa các giá trị ghi đè rồi chạy lại:

```powershell
$env:DB_URL = $null
$env:DB_USER = $null
$env:DB_PASSWORD = $null
$env:PORT = '8082'
.\scripts\start-demo.bat
```

## Tài liệu chính thức

- [DBeaver PostgreSQL connection](https://dbeaver.com/docs/dbeaver/Database-driver-PostgreSQL/)
- [PostgreSQL JDBC](https://jdbc.postgresql.org/documentation/use/)
- [Liquibase SQL changelogs](https://docs.liquibase.com/oss/user-guide-4-33/sql-changelog-example)
