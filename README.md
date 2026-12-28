# SOLE Shoe Store — Angular / Spring Boot / PostgreSQL

Bản chuyển đổi độc lập của cửa hàng giày. Dự án được chia theo cấu trúc quen thuộc của từng công nghệ: Angular SPA trong `client/`, Spring Boot REST API trong `server/`, và công cụ chuyển dữ liệu trong `migration/`.

## Công nghệ và yêu cầu

- Angular 21, TypeScript, Angular Router và HttpClient.
- Java 21+, Spring Boot 4.2.1, Spring MVC, Spring Security và Spring JDBC.
- PostgreSQL tại `localhost:5432`.
- Node.js 22+ và npm để chạy Angular, script gốc và công cụ migration.
- Windows PowerShell cho lệnh `npm run dev:server`.

## Cấu hình lần đầu

1. Tạo file `.env` từ mẫu nếu máy chưa có file này:

   ```powershell
   Copy-Item .env.example .env
   ```

2. Điền các giá trị local trong `.env`:
   - Đặt `DATABASE_PASSWORD` và `PG_PASSWORD` thành mật khẩu PostgreSQL.
   - Tạo `JWT_ACCESS_SECRET` ngẫu nhiên dài tối thiểu 32 ký tự.
   - `MONGODB_URI` chỉ cần khi chạy lại bước nhập dữ liệu từ MongoDB.

3. Cài dependency của Angular:

   ```powershell
   npm install --prefix client
   ```

   Chỉ khi cần tạo database hoặc nhập dữ liệu MongoDB, cài thêm dependency migration:

   ```powershell
   npm install --prefix migration
   ```

`.env` chứa thông tin riêng của máy và bị `.gitignore` loại khỏi Git. Không đưa file `.env` lên source control.

## Chạy frontend và backend

Mở hai terminal tại thư mục gốc `shoes-store-migrate`.

Terminal thứ nhất chạy Spring Boot và Flyway:

```powershell
npm run dev:server
```

Terminal thứ hai chạy Angular:

```powershell
npm run dev:client
```

Mở `http://localhost:4201`. Angular proxy `/api` tới Spring Boot ở `http://localhost:8080`; API dùng prefix `/api/v1` và health check là `http://localhost:8080/api/v1/health`. Spring Boot cần vài giây để khởi động: trước khi đăng nhập, chờ log `Started ShoeStoreApplication` hoặc đến khi health check trả `status: ok`. Nếu client mở trước, hãy đợi backend sẵn sàng rồi thử lại.

Có thể chạy các script khác từ thư mục gốc:

```powershell
npm run build:client
npm run db:create
npm run db:import:mongo
```

`db:create` và `db:import:mongo` cần dependency trong `migration/`. Lệnh import dùng MongoDB nguồn được khai báo ở `MONGODB_URI`; không chạy nếu chỉ cần mở ứng dụng với dữ liệu PostgreSQL đã có.

## Khởi tạo và nhập dữ liệu MongoDB

Chỉ cần làm các bước này khi thiết lập database mới hoặc muốn chạy lại importer:

1. Bật PostgreSQL và cấu hình `PG_*` trong `.env`.
2. Tạo database đích:

   ```powershell
   npm run db:create
   ```

3. Khởi động backend bằng `npm run dev:server` để Flyway tạo schema.
4. Ở terminal khác, nhập dữ liệu:

   ```powershell
   npm run db:import:mongo
   ```

Importer dùng transaction và `ON CONFLICT`, giữ ID MongoDB dưới dạng chuỗi 24 ký tự, chuyển các mảng con thành bảng quan hệ và giữ tag/ảnh/snapshot phù hợp trong JSONB. Lỗi sẽ rollback transaction. Database đích không bị xóa và MongoDB nguồn không bị thay đổi.

## Dữ liệu đã chuyển

MongoDB nguồn `shoes_store` có 12 collection và 896 document. Database PostgreSQL `shoes_store_migrate` đã được nhập và đối chiếu các nhóm dữ liệu:

| Nhóm | Bản ghi |
| --- | ---: |
| Danh mục / sản phẩm / biến thể | 13 / 117 / 668 |
| Người dùng / địa chỉ | 4 / 3 |
| Giỏ hàng / dòng giỏ hàng | 4 / 4 |
| Wishlist / dòng wishlist | 4 / 9 |
| Mã giảm giá / phiên refresh | 13 / 23 |
| Đơn hàng / dòng hàng | 18 / 19 |
| Lịch sử trạng thái / thanh toán | 69 / 30 |
| Đánh giá / lịch sử kho | 9 / 684 |
| Hội thoại / tin nhắn | 1 / 6 |

## Build và tài liệu theo module

```powershell
npm run build:client
cd server
.\mvnw.cmd -DskipTests package
```

- Backend, API, security và Flyway: [`server/README.md`](server/README.md)
- Angular, proxy và build: [`client/README.md`](client/README.md)
- MongoDB sang PostgreSQL: [`migration/README.md`](migration/README.md)

## Cấu trúc thư mục

```text
shoes-store-migrate/
├── client/                 # Angular SPA
├── server/                 # Spring Boot API, Flyway và Maven Wrapper
├── migration/              # Tạo database và nhập MongoDB → PostgreSQL
├── .env.example
├── .gitignore
├── package.json            # npm scripts cho dev, build và migration
└── README.md
```
