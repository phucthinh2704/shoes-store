# Spring Boot API

REST API cho cửa hàng giày, viết bằng Java 21 và Spring Boot 4.2.1. Backend dùng Spring MVC, Spring Security, JWT, Spring JDBC và PostgreSQL; Flyway quản lý schema.

## Chạy local

Đảm bảo PostgreSQL đang chạy ở `localhost:5432`, `.env` ở thư mục gốc đã có các giá trị `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD` và `JWT_ACCESS_SECRET`, rồi chạy từ root dự án:

```powershell
npm run dev:server
```

Lệnh gọi `server/scripts/run-local.ps1`, nạp biến trong `.env`, rồi chạy Maven Wrapper. Flyway tự kiểm tra và áp dụng migration khi backend khởi động. Backend mặc định nghe ở `http://localhost:8080`; health check là `/api/v1/health`. Đợi log `Started ShoeStoreApplication` hoặc health trả `status: ok` trước khi thử đăng nhập; cổng chưa mở trong lúc Spring Boot đang khởi động sẽ khiến Angular proxy báo `ECONNREFUSED`.

Có thể chạy trực tiếp từ root bằng `server\scripts\run-local.ps1`.

## Build

```powershell
cd server
.\mvnw.cmd -DskipTests package
```

JAR chạy được tạo tại `server/target/shoes-store-server.jar`.

## Tổ chức mã nguồn

- `src/main/java/.../api/` — REST controllers, response envelope và xử lý lỗi.
- `src/main/java/.../auth/` — JWT, refresh session và xác thực BCrypt.
- `src/main/java/.../service/` — nghiệp vụ catalog, tài khoản, giỏ hàng, đơn hàng, kho, review, chat và admin.
- `src/main/java/.../config/` — Spring Security, CORS và cấu hình ứng dụng.
- `src/main/resources/application.yml` — cấu hình server và PostgreSQL qua biến môi trường.
- `src/main/resources/db/migration/` — schema PostgreSQL do Flyway quản lý.
- `scripts/run-local.ps1` — nạp `.env` và chạy Spring Boot trên Windows.
- `mvnw.cmd`, `mvnw`, `.mvn/wrapper/` — Maven Wrapper.

## API

API dùng prefix `/api/v1` và response envelope `{ success, data, meta }`. Nhóm endpoint gồm auth, users, categories, products, cart, wishlist, coupons, orders, reviews, inventory, chat và admin. Angular dev server ở cổng 4201 proxy `/api` tới cổng 8080.
