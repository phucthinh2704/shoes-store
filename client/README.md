# Angular Client

Angular 21 SPA cho cửa hàng giày. Development server mặc định chạy tại `http://localhost:4201` và proxy các request `/api` tới Spring Boot ở `http://localhost:8080`.

## Cài dependency và chạy

Từ thư mục `shoes-store-migrate`:

```powershell
npm install --prefix client
npm run dev:client
```

Hoặc chạy bên trong `client/`:

```powershell
npm install
npm start
```

Client gọi REST API dưới prefix `/api/v1`. Hãy khởi động backend bằng `npm run dev:server` trước khi dùng các chức năng cần dữ liệu.

## Build

Từ root:

```powershell
npm run build:client
```

Hoặc từ `client/`:

```powershell
npm run build
```

Artifact production nằm trong `client/dist/client/`.

## Tổ chức mã nguồn

- `src/app/core/` — models, API client, auth và toast service.
- `src/app/features/` — catalog, product detail, cart, workspace và chat.
- `src/app/` — app shell, routing và component gốc.
- `src/styles.css` — theme và style dùng chung.
- `proxy.conf.json` — proxy API cho Angular dev server.

Angular CLI có thể chạy `npm test` trong thư mục `client/` khi cần; hiện quy trình build không chạy test suite.
