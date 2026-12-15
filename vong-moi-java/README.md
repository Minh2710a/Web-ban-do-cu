# Vòng Mới — mua bán và trao đổi đồ cũ

Backend **Spring Boot 2.7.18 / Java 11**, frontend **HTML + CSS + JavaScript**, database **PostgreSQL** qua JDBC. Một ứng dụng monolith phục vụ cả API và frontend.

## Cấu trúc

```text
vong-moi-java/
├── backend/
│   ├── pom.xml
│   └── src/main/
│       ├── java/vn/vongmoi/
│       │   ├── DemoApplication.java
│       │   ├── config/       # Cấu hình, đường dẫn, HTTP headers
│       │   ├── controller/   # Spring MVC API
│       │   ├── service/      # Nghiệp vụ, phân quyền, phiên, email
│       │   ├── repository/   # JDBC/JSON, transaction, dữ liệu mẫu
│       │   ├── model/        # RequestContext, ApiError
│       │   ├── util/         # JSON, validation, mật khẩu
│       │   └── tools/        # Công cụ database CLI
│       └── resources/       # application.properties, logging, db/changelog (Liquibase)
├── frontend/                # index.html, app.js, CSS, assets, tools
├── database/
│   ├── schema.sql           # Chỉ dẫn tới changelog; không chạy DDL từ file này
│   ├── config/              # Ví dụ cấu hình và *.local.properties
│   ├── json/                # Dữ liệu JSON cục bộ, không đưa lên Git
│   ├── test-data/           # Dữ liệu kiểm thử JSON cũ, không đưa lên Git
│   └── runtime/             # Instance PostgreSQL cục bộ, không đưa lên Git
├── scripts/                 # Chạy app, demo, setup/dừng database
├── tests/                   # Kiểm thử HTTP và persistence
└── docs/API.md              # Hợp đồng API
```

## Yêu cầu và thư mục chạy lệnh

Cần JDK 11 và Maven 3.6.3 trở lên trên `PATH`. Dùng Node.js 24 nếu chạy bộ kiểm thử hoặc công cụ tạo SVG; chạy website không cần Node.js/npm. PostgreSQL chỉ cần khi chọn `STORE=postgresql` (mặc định).

Các lệnh dưới đây chạy từ thư mục `vong-moi-java`, trừ khi có lệnh `cd` riêng. Ví dụ biến môi trường dùng PowerShell; trên Linux/macOS dùng `export TEN_BIEN=gia_tri`.

## Chạy Spring Boot

Với PostgreSQL, [thiết lập schema và tài khoản ứng dụng](database/README.md) trước khi chạy. Nếu vừa chạy chế độ JSON trong cùng terminal, đặt `$env:STORE = 'postgresql'` để chuyển lại.

Từ thư mục `vong-moi-java`:

```powershell
cd backend
mvn spring-boot:run
```

Mở **http://localhost:8080**. PostgreSQL cần đang chạy và có cấu hình tại `database/config/postgresql.local.properties` (hoặc các biến `DB_URL`, `DB_USER`, `DB_PASSWORD`). Liquibase tự áp dụng schema trước khi đọc dữ liệu khi khởi động (LIQUIBASE_ENABLED=true mặc định).

Trong IDE, import `backend/pom.xml`, chọn JDK 11 rồi chạy `vn.vongmoi.DemoApplication`. Working directory có thể là thư mục dự án hoặc `backend/`; `ProjectPaths` tìm đúng cấu hình và dữ liệu ở thư mục dự án.

Các lệnh tương đương từ thư mục dự án:

```powershell
mvn -f backend/pom.xml spring-boot:run
# Linux/macOS:
sh scripts/run.sh
```

Chạy ngay sau khi clone, không cần PostgreSQL, dùng thư mục JSON riêng:

```powershell
$env:STORE = 'json'
$env:VONGMOI_DATA = 'database/json-local'
mvn -f backend/pom.xml spring-boot:run
```

Lần đầu chạy sẽ tự tạo `database/json-local/store.json` và dữ liệu demo. Các biến `$env:...` còn hiệu lực trong terminal hiện tại; mở terminal mới hoặc đặt lại chúng khi đổi chế độ lưu trữ/cổng chạy.

Đóng gói và chạy JAR từ thư mục dự án:

```powershell
mvn -f backend/pom.xml package
java -jar backend/target/vong-moi.jar
```

JAR chứa embedded Tomcat, JDBC driver và frontend. Cấu hình, dữ liệu và mật khẩu nằm ngoài JAR. Khi triển khai ngoài cây mã nguồn, đặt `VONGMOI_HOME` tới thư mục chứa `database/`, hoặc dùng đường dẫn tuyệt đối cho `DB_CONFIG` và `VONGMOI_DATA`. Dependency đã có trong cache có thể dùng Maven với `-o`.

## Demo trên Windows

Chỉ dùng sau khi đã [khởi tạo instance PostgreSQL riêng](database/README.md) tại `database/runtime/postgresql-data/`, cổng 5434, và có các file cấu hình cục bộ. Script không tự cài PostgreSQL hoặc tạo instance trên máy mới. Từ thư mục dự án:

```powershell
$env:PORT = '8082'
.\scripts\start-demo.bat
```

Nếu chạy lần đầu trên máy mới, chạy `.\scripts\setup-db.bat --bootstrap-local` trước. Máy đã có `database/config/postgresql.local.properties` và cluster local thì chỉ cần lệnh start ở trên. Setup mới sinh mật khẩu ngẫu nhiên; không dùng một mật khẩu cố định cho mọi bản clone. DBeaver chỉ dùng để quản lý dữ liệu, không cần mở để chạy website.

Script đóng gói bằng Maven, khởi động PostgreSQL riêng tại **127.0.0.1:5434** nếu cần, đặt `STORE=postgresql`, `DEMO_MODE=true`, `DB_CONFIG=database/config/postgresql.local.properties`, rồi chạy Spring Boot. Mở **http://localhost:8082/#messages**; nếu đã đặt `PORT`, script dùng cổng đó thay cho 8082. Các instance PostgreSQL khác ở cổng 5432 hoặc 5433 không bị chỉnh sửa.

Cluster dự án không tự khởi động cùng Windows. Sau khi khởi động lại máy, chạy lại `start-demo.bat` trước khi kết nối DBeaver. Mở DBeaver hoặc chạy Maven trực tiếp không tự khởi động database. Để chỉ chạy database, xem [lệnh khởi động và kiểm tra trạng thái](database/README.md#khởi-động-riêng-database-sau-khi-khởi-động-lại-máy).

Các tài khoản dưới đây được tạo khi khởi tạo dữ liệu demo mới, áp dụng cho cả PostgreSQL và JSON:

| Người dùng | Email | Mật khẩu |
|---|---|---|
| Người mua / chủ balo | `demo@vongmoi.vn` | `Demo@123` |
| Minh Anh | `minh@vongmoi.vn` | `Demo@123` |
| Linh Nguyễn | `linh@vongmoi.vn` | `Demo@123` |
| Hoàng Nam | `nam@vongmoi.vn` | `Demo@123` |
| Quản trị viên | `admin@vongmoi.vn` | `Admin@123` |

Dữ liệu demo mới có 12 tin đã duyệt, 1 tin chờ duyệt, 4 hội thoại và 16 tin nhắn mẫu. Hội thoại mẫu chỉ được thêm một lần; dữ liệu cũ có thể khác nếu sản phẩm đã đổi trạng thái hoặc đã có hội thoại tương ứng. Dùng hai trình duyệt hoặc cửa sổ ẩn danh để thử chat hai chiều; các tab thường chia sẻ cookie. Tin nhắn mới được lưu thật và cập nhật trong khoảng 5 giây, không có bot tự trả lời.

## DBeaver và Liquibase

Xem [hướng dẫn database](database/README.md) để tạo PostgreSQL local, mở bảng `users` trong DBeaver và thêm migration. Changelog nằm trong `backend/src/main/resources/db/changelog/`; thêm changeset mới thay vì sửa changeset đã áp dụng. Migration tự chạy khi ứng dụng khởi động; để chạy riêng, dùng [công cụ `DbMigrate`](database/README.md#liquibase-sửa-schema-có-lịch-sử).

Kết nối DBeaver local: `127.0.0.1:5434`, database `vong_moi`, user `vong_moi_app`. Giá trị `password=` trong `database/config/postgresql.local.properties` là mật khẩu kết nối thật, không mã hóa. Khi đổi mật khẩu, cần đổi cả PostgreSQL role và file này, cập nhật comment nếu có, cập nhật DBeaver rồi restart backend. Mật khẩu DB độc lập với mật khẩu đăng nhập website.

## Cấu hình

| Biến môi trường | Mặc định / ý nghĩa |
|---|---|
| `HOST`, `PORT` | `127.0.0.1`, `8080`; demo chỉ cho phép bind loopback |
| `STORE` | `postgresql`; đặt đúng `json` để dùng file JSON |
| `LIQUIBASE_ENABLED` | `true`; tự chạy migration trước khi đọc dữ liệu |
| `DB_CONFIG` | `database/config/postgresql.local.properties` |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Ghi đè từng giá trị `url`, `user`, `password` trong file cấu hình |
| `VONGMOI_DATA` | `database/json`; thư mục chứa `store.json`, cũng là nguồn nhập JSON vào PostgreSQL |
| `IMPORT_JSON` | `true`; chỉ nhập JSON nếu PostgreSQL chưa có dữ liệu ứng dụng và file tồn tại |
| `VONGMOI_HOME` | Gốc để phân giải đường dẫn cấu hình/dữ liệu; mặc định tự tìm từ working directory |
| `DEMO_MODE` | `true`; tạo dữ liệu mẫu khi kho dữ liệu mới được khởi tạo |
| `PUBLIC_ORIGIN`, `COOKIE_SECURE` | Origin công khai được phép gửi yêu cầu ghi; cookie Secure mặc định `false` |

Ứng dụng đọc biến môi trường và file properties; không tự nạp file `.env`. Khi đặt đường dẫn dữ liệu/cấu hình ngoài các thư mục đã ignore, cần bổ sung quy tắc tương ứng vào `.gitignore` gốc.

## Nghiệp vụ và dữ liệu

Ứng dụng hỗ trợ đăng ký/xác thực email, đăng nhập, đăng tin kèm ảnh, tìm kiếm/lọc, yêu thích, chat, trao đổi sản phẩm, hoàn tất giao dịch, đánh giá, báo cáo và quản trị. Không có thanh toán online hoặc phí đăng tin.

Luồng xử lý: `HttpController → MarketplaceService → ApplicationRepository → PostgresStore` (hoặc JSON). Spring tạo và nối các bean. Repository quản lý transaction JDBC trực tiếp; mỗi request API dùng cùng một khóa đồng bộ. Không dùng `@Transactional` chồng lên transaction hiện có.

Các bảng: `app_state`, `users`, `listings`, `listing_images`, `conversations`, `messages`, `favorites`, `reviews`, `reports`. Ghi dữ liệu dùng transaction và khóa bảng điều phối. Backend tải bảng vào bộ nhớ trong phạm vi request, phù hợp đồ án nhỏ; dữ liệu lớn cần truy vấn phân trang và connection pool.

PostgreSQL đã có schema nhưng chưa có dữ liệu ứng dụng có thể nhập `database/json/store.json` lần đầu (hoặc `store.json` trong `VONGMOI_DATA`); file gốc được giữ nguyên. Không có file JSON thì backend tự khởi tạo dữ liệu theo `DEMO_MODE`. `IMPORT_JSON=false` bỏ bước nhập. `STORE=json` dùng file JSON, mặc định tại `database/json/store.json`. `database/test-data/` chỉ giữ dữ liệu kiểm thử cũ, runner hiện tại không dùng thư mục này.

Mật khẩu PBKDF2-HMAC-SHA256 210.000 vòng, salt riêng. Cookie HttpOnly/SameSite=Lax; phiên 24 giờ trong bộ nhớ nên restart cần đăng nhập lại. Backend kiểm tra quyền chat, chủ tin, admin và đánh giá.

## Email và môi trường thật

Chưa cấu hình SMTP: demo hiển thị mã xác thực thử nghiệm. Email thật cần `SMTP_HOST`, `SMTP_PORT` (587 STARTTLS hoặc 465 TLS), `SMTP_USER`, `SMTP_PASSWORD`, `SMTP_FROM`; nhà cung cấp cần hỗ trợ AUTH LOGIN. Chưa kiểm thử dịch vụ email thật.

Production dùng database riêng, `DEMO_MODE=false` và `IMPORT_JSON=false`; lần khởi tạo cần `ADMIN_EMAIL`, `ADMIN_PASSWORD` tối thiểu 12 ký tự. Backend từ chối database demo trong production. Dùng HTTPS reverse proxy, `PUBLIC_ORIGIN`, `COOKIE_SECURE=true`, TLS xác minh chứng chỉ khi DB ở máy khác. Không đưa `*.local.properties`, runtime hoặc dữ liệu riêng vào Git/ZIP; `.gitignore` không lọc file khi nén thư mục bằng công cụ ZIP.

## Kiểm thử

### PostgreSQL — kiểm thử tự động

Khởi động PostgreSQL local bằng demo ở trên. Mở terminal thứ hai trong `vong-moi-java` (Node.js 24, cổng 8081 trống):

```powershell
node tests/run-tests.mjs --postgres
```

Runner dùng cấu hình admin setup để tạo database/role mới có tên `vong_moi_test_<id>` cho mỗi lần chạy, không sửa database `vong_moi`. Runner gọi Maven, áp dụng Liquibase, chạy JAR tại 8081, kiểm tra 11 nhóm API và 2 nhóm chat, restart rồi kiểm tra persistence. Dừng website demo bằng Ctrl+C trước khi chạy test để Maven có thể build lại JAR; PostgreSQL vẫn chạy. Thành công kết thúc bằng `PASS: monolith regression suites and persistence after restart.`

Website test được dừng tự động. Log và cấu hình kết nối test nằm trong `backend/target/test-runs/`; database/role test được giữ lại để kiểm tra. `mvn clean` xóa file test cục bộ, không xóa database PostgreSQL. `mvn package` chỉ đóng gói, không chạy các bài kiểm thử Node.js này.

### JSON — kiểm thử không cần database

```powershell
node tests/run-tests.mjs
```

Runner chạy cùng các nhóm kiểm thử với kho JSON mới, dùng cổng 8081 và tự kiểm tra dữ liệu sau restart. Cả hai chế độ kiểm tra quyền truy cập và việc không công khai source/config/changelog qua HTTP.

### PostgreSQL — chạy test thủ công

Kiểm thử PostgreSQL dùng database `vong_moi_test` riêng do công cụ setup tạo. Các bài test ghi dữ liệu và giả định dữ liệu demo ban đầu, vì vậy dùng database test mới/chưa bị thay đổi bởi lần test trước. Trong cửa sổ thứ nhất:

```powershell
$env:STORE = 'postgresql'
$env:DEMO_MODE = 'true'
$env:DB_CONFIG = 'database/config/postgresql-test.local.properties'
$env:PORT = '8081'
$env:IMPORT_JSON = 'false'
mvn -f backend/pom.xml spring-boot:run
```

Trong cửa sổ thứ hai:

```powershell
node --test --test-isolation=none tests/api.test.mjs
node --test --test-isolation=none tests/demo-chat.test.mjs
```

Restart server test với cùng database rồi chạy `node tests/persistence-check.mjs`. Các lệnh trên dùng cổng 8081; riêng bộ chat và persistence cố định địa chỉ này. Bảo đảm `DB_URL`, `DB_USER`, `DB_PASSWORD` không ghi đè cấu hình database test.

Xem [database và công cụ quản lý](database/README.md), [frontend](frontend/README.md), [hợp đồng API](docs/API.md).

## Dừng demo

Nhấn **Ctrl+C** tại terminal chạy website. Nếu muốn dừng cả cluster local ở 5434, chạy `.\scripts\stop-database.bat` từ thư mục dự án. Lần sau `.\scripts\start-demo.bat` sẽ khởi động lại database và website.
