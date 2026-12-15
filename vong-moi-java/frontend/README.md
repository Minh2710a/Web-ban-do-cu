# Frontend

Giao diện dùng HTML, CSS và JavaScript thuần, được Spring Boot phục vụ cùng origin với API. Không có bước build npm hoặc server frontend riêng.

## Cấu trúc

| File/thư mục | Vai trò |
|---|---|
| `index.html` | Trang chính, bố cục và biểu tượng SVG dùng chung |
| `app.js` | Giao diện, điều hướng bằng hash, gọi `/api/`, đăng nhập, đăng tin, chat và quản trị |
| `styles.css` | Điểm vào CSS, import `base.css` |
| `base.css` | Kiểu dáng và bố cục responsive |
| `assets/` | Favicon, ảnh thay thế và SVG sản phẩm |
| `tools/generate-art.mjs` | Công cụ tùy chọn để tạo lại SVG sản phẩm |

## Chạy và chỉnh sửa

Với PostgreSQL local đã setup, từ thư mục `vong-moi-java`:

```powershell
$env:PORT = '8082'
.\scripts\start-demo.bat
```

Mở **http://localhost:8082**, đăng nhập `demo@vongmoi.vn` / `Demo@123`. Script chạy cả backend và frontend, kết nối PostgreSQL ở 5434. Máy mới cần chạy `.\scripts\setup-db.bat --bootstrap-local` trước; xem [hướng dẫn database](../database/README.md). DBeaver là công cụ xem/sửa dữ liệu, không cần mở cùng website. Mật khẩu PostgreSQL nằm trong file local và khác mật khẩu website.

Để chạy bản demo JSON khi chưa cấu hình PostgreSQL:

```powershell
$env:STORE = 'json'
$env:VONGMOI_DATA = 'database/json-local'
$env:PORT = '8080'
mvn -f backend/pom.xml spring-boot:run
```

Mở **http://localhost:8080**. Không mở trực tiếp `index.html` bằng `file://`, vì giao diện cần các đường dẫn `/api/` và tài nguyên do backend phục vụ. Để dùng PostgreSQL, xem [hướng dẫn database](../database/README.md) và đặt `STORE=postgresql` trước khi chạy.

Maven chép frontend vào `static/` trong classpath và JAR. Sau khi sửa HTML/CSS/JavaScript, dừng rồi chạy lại lệnh Maven để chép tài nguyên mới; nếu chạy JAR thì đóng gói lại bằng `mvn -f backend/pom.xml package` rồi khởi động lại JAR. Dự án chưa cấu hình tự tải lại tài nguyên nguồn.

Các màn hình dùng hash như `#exchange`, `#favorites`, `#mine`, `#messages`, `#admin`. Phiên đăng nhập dùng cookie từ backend. Chat lấy tin nhắn mới bằng polling khoảng 5 giây; dùng hai trình duyệt hoặc cửa sổ ẩn danh để thử hai tài khoản.

Kiểm thử API và frontend với database thật: mở terminal thứ hai trong `vong-moi-java`, chạy `node tests/run-tests.mjs --postgres` (Node.js 24, cổng 8081 trống). Runner tạo database test riêng, kiểm tra API/chat và dữ liệu sau restart; dừng website demo bằng Ctrl+C trước khi chạy test để Maven có thể build lại JAR; PostgreSQL vẫn chạy. Nhấn Ctrl+C để dừng website demo; chạy `.\scripts\stop-database.bat` nếu muốn dừng cả PostgreSQL local.

## Ảnh và công cụ SVG

Ảnh mẫu dùng URL Unsplash; nếu tải lỗi, `app.js` chuyển sang SVG tương ứng trong `assets/products/` hoặc `assets/placeholder.svg`. Các SVG đã có trong mã nguồn nên không cần tạo lại để chạy website.

Nếu muốn tạo lại bộ SVG, chạy bằng Node.js từ thư mục `vong-moi-java`:

```powershell
node frontend/tools/generate-art.mjs
```

Lệnh này ghi lại các SVG sản phẩm; kiểm tra thay đổi trước khi commit. Maven không đóng gói `tools/` và README này vào frontend công khai.

Xem [hướng dẫn dự án và kiểm thử](../README.md), [hợp đồng API](../docs/API.md). Quy tắc ignore dùng chung tại [`.gitignore` gốc](../../.gitignore); tài nguyên trong `assets/` vẫn được đưa lên GitHub.
