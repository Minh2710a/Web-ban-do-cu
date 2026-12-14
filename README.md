# Dự án Vòng Mới

Website mua bán và trao đổi đồ cũ, dùng **Spring Boot 2.7.18 / Java 11**, **HTML + CSS + JavaScript thuần** và **MariaDB qua JDBC**. Backend phục vụ cả API và frontend trong cùng một ứng dụng; có chế độ JSON để chạy thử khi chưa cài database.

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

## Chạy nhanh sau khi clone

Cài **JDK 11** và **Maven 3.6.3 trở lên**, bảo đảm `java` và `mvn` có trên `PATH`. Từ thư mục gốc repository, chạy trong PowerShell:

```powershell
cd vong-moi-java
$env:STORE = 'json'
$env:VONGMOI_DATA = 'database/json-local'
mvn -f backend/pom.xml spring-boot:run
```

Mở **http://localhost:8080**. Lần đầu ứng dụng tự tạo dữ liệu và tài khoản demo; đăng nhập bằng `demo@vongmoi.vn` / `Demo@123`, hoặc `admin@vongmoi.vn` / `Admin@123` để xem quản trị. Không cần npm hoặc server frontend riêng.

Để dùng MariaDB, làm theo [hướng dẫn thiết lập database](vong-moi-java/database/README.md), đặt `STORE=mariadb` rồi chạy ứng dụng. Script `vong-moi-java/scripts/start-demo.bat` dùng cổng web **8082** mặc định và chỉ khởi động được instance MariaDB riêng ở **3307** đã khởi tạo; script không tự cài database trên máy mới.

## Tài liệu

- [Hướng dẫn dự án](vong-moi-java/README.md): chạy bằng Maven/IDE/JAR, cấu hình, tài khoản demo và kiểm thử.
- [Frontend](vong-moi-java/frontend/README.md): cấu trúc giao diện, tài nguyên và cách cập nhật.
- [Database](vong-moi-java/database/README.md): thiết lập MariaDB, lưu trữ JSON và công cụ quản lý.
- [API](vong-moi-java/docs/API.md): các endpoint và quyền truy cập.

## Quản lý bằng Git

Dùng thư mục chứa README này làm gốc repository để [.gitignore](.gitignore) áp dụng cho toàn bộ dự án. File này bỏ qua kết quả build, cấu hình và mật khẩu cục bộ, dữ liệu JSON, runtime/backup database, log và thiết lập IDE. Schema SQL, cấu hình mẫu, mã nguồn, tài nguyên frontend và kiểm thử vẫn được đưa lên GitHub.

Các thư mục dữ liệu và file `*.local.properties` không có trong bản clone mới; cần khởi tạo trên từng máy theo hướng dẫn. Nếu một file đã được Git theo dõi từ trước, thêm vào `.gitignore` không tự bỏ theo dõi file đó.
