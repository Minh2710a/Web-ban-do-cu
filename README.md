# Dự án Vòng Mới

Website mua bán và trao đổi đồ cũ, dùng **Spring Boot 2.7.18 / Java 11**, **HTML + CSS + JavaScript thuần** và **PostgreSQL qua JDBC**. Backend phục vụ cả API và frontend trong cùng một ứng dụng; có chế độ JSON để chạy thử khi chưa cài database.

## Cấu trúc repository

```text
cnpm/
├── .gitignore              # Quy tắc ignore duy nhất cho toàn repository
├── README.md
└── vong-moi-java/
    ├── backend/            # Maven, Spring Boot và công cụ database
    ├── frontend/           # Giao diện và tài nguyên tĩnh
    ├── database/           # Schema SQL và cấu hình mẫu
    ├── scripts/            # Chạy ứng dụng, thiết lập/dừng database
    ├── tests/              # Kiểm thử HTTP, chat và lưu dữ liệu sau restart
    └── docs/API.md
```

## Chạy thử với PostgreSQL trên Windows

Cần **JDK 11**, **Maven 3.6.3+** và **PostgreSQL**; `java` và `mvn` phải có trên `PATH`. Mở PowerShell mới tại thư mục gốc repository:

```powershell
cd vong-moi-java
# Chỉ chạy setup lần đầu trên máy mới; máy đã có cấu hình thì bỏ qua:
.\scripts\setup-db.bat --bootstrap-local

# Mỗi lần muốn chạy website với database:
$env:PORT = '8082'
.\scripts\start-demo.bat
```

Mở **http://localhost:8082**. Đăng nhập bằng `demo@vongmoi.vn` / `Demo@123`, hoặc `admin@vongmoi.vn` / `Admin@123` để xem quản trị. Script build JAR, khởi động PostgreSQL riêng ở **127.0.0.1:5434** rồi chạy website. Liquibase tự áp dụng migration trước khi ứng dụng đọc dữ liệu. Giữ cửa sổ này mở; không cần chạy DBeaver hoặc server frontend để website hoạt động.

Cluster dự án không được đăng ký tự khởi động cùng Windows. Sau khi khởi động lại máy, chạy lại `start-demo.bat`; mở DBeaver không khởi động database. Nếu chỉ cần database để dùng DBeaver, xem [cách khởi động riêng PostgreSQL](vong-moi-java/database/README.md#khởi-động-riêng-database-sau-khi-khởi-động-lại-máy).

Setup mặc định dùng `C:/Program Files/PostgreSQL/18/bin`; nếu cài ở nơi khác, đặt `$env:POSTGRES_BIN` tới thư mục `bin` trước khi chạy. Xem [hướng dẫn database](vong-moi-java/database/README.md) nếu dùng PostgreSQL server có sẵn hoặc gặp lỗi kết nối.

## Kiểm thử với database thật

Cài **Node.js 24**. Khi PostgreSQL đã chạy, mở PowerShell thứ hai tại thư mục gốc repository:

```powershell
cd vong-moi-java
node tests/run-tests.mjs --postgres
```

Runner tự tạo database test mới, build/chạy website test ở cổng **8081**, kiểm tra 11 nhóm API, 2 nhóm chat và dữ liệu sau restart. Kết quả thành công kết thúc bằng `PASS: monolith regression suites and persistence after restart.` Cổng 8081 phải trống; dừng website demo bằng Ctrl+C trước khi chạy test để Maven có thể build lại JAR; PostgreSQL vẫn chạy. Runner không sửa database `vong_moi` và tự dừng website test.

Để dừng demo, nhấn **Ctrl+C** trong cửa sổ chạy website, sau đó chạy `.\scripts\stop-database.bat` từ `vong-moi-java` nếu muốn dừng cả PostgreSQL local.

## Chạy JSON khi chưa có PostgreSQL

Từ `vong-moi-java`:

```powershell
$env:STORE = 'json'
$env:VONGMOI_DATA = 'database/json-local'
$env:PORT = '8080'
mvn -f backend/pom.xml spring-boot:run
```

Mở **http://localhost:8080**. Chạy `node tests/run-tests.mjs` để kiểm thử riêng chế độ JSON.

## PostgreSQL, DBeaver và Liquibase

Kết nối DBeaver bằng driver **PostgreSQL** tới `127.0.0.1:5434`, database `vong_moi`, user `vong_moi_app`; lấy mật khẩu từ `database/config/postgresql.local.properties` (không commit). Giá trị `password=` là mật khẩu thật dạng văn bản, không phải chuỗi mã hóa. Mật khẩu website demo ở trên là tài khoản khác. Liquibase quản lý schema, bao gồm bảng `users`; cách thêm migration và đổi mật khẩu DB nằm trong [hướng dẫn database](vong-moi-java/database/README.md).

## Tài liệu

- [Hướng dẫn dự án](vong-moi-java/README.md): chạy bằng Maven/IDE/JAR, cấu hình, tài khoản demo và kiểm thử.
- [Frontend](vong-moi-java/frontend/README.md): cấu trúc giao diện, tài nguyên và cách cập nhật.
- [Database](vong-moi-java/database/README.md): thiết lập PostgreSQL, lưu trữ JSON và công cụ quản lý.
- [API](vong-moi-java/docs/API.md): các endpoint và quyền truy cập.

## Quản lý bằng Git

Dùng thư mục chứa README này làm gốc repository để [.gitignore](.gitignore) áp dụng cho toàn bộ dự án. File này bỏ qua kết quả build, cấu hình và mật khẩu cục bộ, dữ liệu JSON, runtime/backup database, log và thiết lập IDE. Schema SQL, cấu hình mẫu, mã nguồn, tài nguyên frontend và kiểm thử vẫn được đưa lên GitHub.

Các thư mục dữ liệu và file `*.local.properties` không có trong bản clone mới; cần khởi tạo trên từng máy theo hướng dẫn. Nếu một file đã được Git theo dõi từ trước, thêm vào `.gitignore` không tự bỏ theo dõi file đó.
