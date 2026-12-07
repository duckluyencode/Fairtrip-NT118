# TripFair web-admin

Trang quản trị của TripFair: thống kê, giá công bố của địa điểm, danh sách người dùng, xem và xóa chuyến đi. Làm bằng React Admin (Vite, TypeScript), chạy trên máy và gọi API của server TripFair.

## Yêu cầu

- Node.js 24 trở lên.
- Một tài khoản TripFair có vai trò admin (`users.role = ADMIN`). Tài khoản thường đăng nhập sẽ bị từ chối.

## Chạy

```bash
cd admin
npm install
cp .env.example .env   # tùy chọn: đổi server mà web-admin gọi tới
npm run dev
```

Mở http://localhost:5173 và đăng nhập bằng email (hoặc số điện thoại) và mật khẩu của tài khoản admin.

`VITE_API_TARGET` trong `.env` là server nhận các request `/api` (mặc định là server chung `https://3-24-16-117.sslip.io`). Vite chuyển tiếp request từ trình duyệt tới server đó, nên backend không cần cấu hình CORS.

## Chức năng

- **Thống kê**: tổng số người dùng, chuyến đi, địa điểm; số chuyến đã lập lộ trình trên tổng số chuyến; người dùng mới 7 ngày gần nhất; 5 địa điểm được bình chọn "Muốn đi" nhiều nhất.
- **Địa điểm**: đặt, sửa hoặc xóa giá công bố (VND/người, kèm nhà cung cấp). App Android hiện giá này là giá chính thức, không có dấu ~. Địa điểm lấy từ Google Places nên không thêm hay xóa địa điểm ở đây.
- **Người dùng**: chỉ xem.
- **Chuyến đi**: xem và xóa. Xóa chuyến xóa luôn thành viên, phiếu bình chọn và lộ trình của chuyến.

## Lệnh

- `npm run dev`: chạy web-admin ở http://localhost:5173
- `npm run build`: kiểm tra kiểu (TypeScript) và build ra `dist/`
- `npm run lint`: kiểm tra code bằng oxlint
