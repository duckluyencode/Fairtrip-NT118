# Web-admin (React Admin)

Trang quản trị cho video tái lập NT118: thống kê và quản lý dữ liệu. Quy tắc chung ở [CLAUDE.md gốc](../CLAUDE.md); API phía server ở `backend/src/admin/`.

## Lệnh (chạy trong `admin/`)
- `npm install`, `npm run dev` (http://localhost:5173), `npm run build` (tsc + Vite), `npm run lint` (oxlint).
- CI: `.github/workflows/admin-ci.yml` chạy lint và build cho mọi PR chạm `admin/`.

## Quy ước
- Chỉ chạy trên máy, không deploy. Vite chuyển tiếp `/api` tới `VITE_API_TARGET` (mặc định server chung), nên backend không bật CORS.
- Đăng nhập bằng tài khoản app có `role = ADMIN` qua `POST /auth/login`; token lưu trong `localStorage`, gặp 401 thì gọi `POST /auth/refresh` một lần rồi thử lại, vẫn 401 thì đăng xuất (`src/api.ts`, `src/authProvider.ts`).
- `src/dataProvider.ts` dùng `ra-data-json-server` trỏ vào `/api/v1/admin` (`_start`, `_end`, `_sort`, `_order`, header `X-Total-Count`); riêng `update` gửi `PATCH` chỉ với các trường giá.
- Giao diện tiếng Việt: nhãn đặt trực tiếp trong component, chữ có sẵn của React Admin dịch trong `src/i18n.ts`.
- Biểu đồ vẽ bằng `Box` của MUI, không thêm thư viện biểu đồ.
