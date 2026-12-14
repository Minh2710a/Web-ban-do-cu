# Hợp đồng API Vòng Mới

Backend Java phục vụ frontend và API cùng origin. Bản PostgreSQL demo chạy tại `http://localhost:8082`; bộ test dùng cổng 8081. JSON UTF-8. Các thao tác ghi dùng POST với `Content-Type: application/json`. Lỗi có dạng `{ "error": "Nội dung lỗi" }`, HTTP 400/401/403/404/409/413/415/429/500/503. Không bật CORS.

Hợp đồng request/response được giữ nguyên khi chuyển sang PostgreSQL. Dữ liệu nằm trong các bảng quan hệ; mỗi request dùng transaction JDBC, các thao tác ghi được điều phối bằng khóa bảng `app_state`. Liquibase quản lý schema trong `backend/src/main/resources/db/changelog/`. Xem `database/README.md`.

| Phương thức | Đường dẫn | Quyền / dữ liệu |
|---|---|---|
| GET | `/api/me` | Công khai, trả user hiện tại, demo và trạng thái cấu hình email |
| POST | `/api/register` | `{name, email, password}`; tài khoản chờ xác thực |
| POST | `/api/verify` | `{email, code}`; mã 6 số, hết hạn 15 phút |
| POST | `/api/resend` | `{email}`; gửi lại mã, giới hạn tần suất |
| POST | `/api/login` | `{email, password}`; cookie phiên HttpOnly, SameSite=Lax |
| POST | `/api/logout` | Hủy phiên hiện tại |
| GET | `/api/listings` | Chỉ tin đã duyệt của tài khoản không bị khóa |
| GET | `/api/listings/:id` | Tin công khai; tin ẩn chỉ chủ tin và admin được xem |
| POST | `/api/listings` | Thành viên; `{title, description, category, condition, price, location, mode, images}` |
| GET | `/api/mine` | Tin của chính người đăng nhập |
| POST | `/api/listings/:id/sold` | Chủ tin; đánh dấu đã giao dịch ngoài hệ thống |
| GET | `/api/favorites` | Danh sách ID yêu thích của người đăng nhập |
| POST | `/api/favorites/:id` | Bật/tắt yêu thích |
| GET | `/api/conversations` | Chỉ các cuộc trò chuyện có người dùng tham gia |
| POST | `/api/conversations` | `{listingId, offerId?}`; tạo hoặc lấy cuộc trò chuyện |
| GET/POST | `/api/conversations/:id/messages` | Hai người tham gia; POST `{text}` |
| POST | `/api/conversations/:id/complete` | Người bán; hoàn tất giao dịch, đánh dấu hai món đồ nếu trao đổi |
| GET | `/api/reviews?user=ID` | Đánh giá công khai của người bán |
| POST | `/api/reviews` | Người mua; `{conversationId, rating, comment}`; 1 đánh giá/giao dịch đã hoàn tất |
| POST | `/api/reports` | `{listingId, reason}`; hạn chế báo cáo trùng và spam |
| GET | `/api/admin` | Admin; người dùng, tin đăng, báo cáo, số liệu |
| POST | `/api/admin/listings/:id` | Admin; `{status: approved/rejected, reason?}` |
| POST | `/api/admin/users/:id` | Admin; `{blocked: boolean}`; không khóa admin |
| POST | `/api/admin/reports/:id` | Admin; `{status: resolved/dismissed}` |

`category`: electronics, furniture, books, fashion, home, sports. `mode`: sell, exchange, both. `condition`: số nguyên 1–100. `price`: số nguyên VNĐ 0–10 tỷ, bán hàng tối thiểu 1.000đ. `images`: 1–4 data URL JPEG/PNG/WebP, mỗi ảnh không quá 1 MiB sau giải mã. Tổng request tối đa 6 MB. Khu vực theo danh sách lựa chọn trong giao diện.

Mật khẩu: PBKDF2-HMAC-SHA256, 210.000 vòng, salt ngẫu nhiên riêng. Phiên ngẫu nhiên 256 bit, 24 giờ, lưu trong bộ nhớ và mất khi khởi động lại. Chặn tài khoản hủy mọi phiên của tài khoản đó. Mã xác thực được băm SHA-256, giới hạn số lần nhập. Backend không tin role/user ID do frontend cung cấp.

Danh sách sản phẩm được tải rồi tìm kiếm/bộ lọc phía trình duyệt. Tin nhắn cập nhật bằng polling 5 giây. Không có thanh toán hoặc giỏ hàng: dự án sử dụng phương án chat trực tiếp theo yêu cầu.
