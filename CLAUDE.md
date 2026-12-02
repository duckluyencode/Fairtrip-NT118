# TripFair — App lộ trình du lịch

## Tổng quan
Đồ án sinh viên: Android app (Kotlin) gợi ý địa điểm và tự sinh lộ trình du lịch theo ngân sách, thời gian; hỗ trợ lộ trình nhóm chia chi phí công bằng. Backend NestJS, sẽ deploy trên AWS (hạ tầng đã dựng trên tài khoản mới nhưng đang tắt, chưa phát hành bản nào). Tiến độ từng bước ở [docs/roadmap.md](docs/roadmap.md).
Mô tả chi tiết: [docs/project-overview.md](docs/project-overview.md). Đây là bản tham khảo, chưa chốt. Khi bản mô tả và CLAUDE.md mâu thuẫn, CLAUDE.md được ưu tiên; khi cả hai chưa rõ thì hỏi tôi.
Thiết kế UI: [Figma](https://www.figma.com/design/o0VGZR03n46tcJonTQ8nQ9/NT118.R13_Group12A).

## Tech stack
- Android: Kotlin, Jetpack Compose, Google Maps SDK, Retrofit/OkHttp, DataStore, FusedLocationProviderClient; Room chưa dùng (hướng phát triển), CameraX chưa dùng (xem Câu hỏi mở)
- Backend: NestJS (Node.js), Prisma, JWT, Docker
- Database: MySQL trên Amazon RDS
- Dịch vụ ngoài đang dùng: Google Places API (New), Routes API, Cloud Vision API (khóa server), Maps SDK for Android (khóa Android)
- Dịch vụ ngoài dự kiến, chưa tích hợp (chờ duyệt đối tác): Klook/GetYourGuide API (vé), Agoda API (lưu trú); hiện dùng giá mẫu và giá ước tính. Tiqets để hướng phát triển
- Hạ tầng: EC2 (chạy backend container, Caddy cấp HTTPS), RDS, ECR (image), SSM Parameter Store (secrets), Security Groups, GitHub Actions (CI backend và Android). Chưa dùng S3: ảnh nhận diện không được lưu

## Cấu trúc repo
Monorepo. Thư mục được tạo dần khi thực sự cần, không scaffold trước.
Khi đề xuất tạo thư mục hoặc module mới: giải thích vai trò của nó trước khi tạo.
Khi có `android/` và `backend/`: lệnh build/test và quy ước riêng của từng phần đặt trong `android/CLAUDE.md` và `backend/CLAUDE.md`; file này chỉ giữ phần dùng chung.

```
.github/     GitHub Actions (CI backend, CI Android)
android/     App Android Kotlin + Jetpack Compose, xem android/CLAUDE.md
backend/     API server NestJS (TypeScript), xem backend/CLAUDE.md
docs/        Tài liệu dự án (mô tả tổng quan, thiết kế database, lộ trình và tiến độ)
CLAUDE.md
README.md
```

## Lệnh thường dùng
- Android: xem [android/CLAUDE.md](android/CLAUDE.md).
- Backend: xem [backend/CLAUDE.md](backend/CLAUDE.md).
- Backend và database chạy trên server chung (EC2 + RDS, https://3-24-16-117.sslip.io); không chạy trên máy cá nhân. Thay đổi backend được kiểm tra bằng CI trên GitHub.

## Cách làm việc với tôi
- Kế hoạch và tiến độ theo dõi ở [docs/roadmap.md](docs/roadmap.md). Đầu mỗi task, nói rõ task thuộc bước nào trong roadmap. PR của bước nào thì cập nhật luôn trạng thái, ngày xong, việc còn lại và nhật ký của bước đó trong cùng PR. Kế hoạch thay đổi thì sửa roadmap trước rồi mới làm.
- Tôi muốn hiểu mọi thứ được tạo ra. Trước khi viết code cho một task: nêu kế hoạch ngắn (file sẽ tạo/sửa, cách tiếp cận) và chờ tôi đồng ý.
- Làm theo bước nhỏ, mỗi bước là một thay đổi kiểm tra được; sau mỗi bước giải thích ngắn đã làm gì và vì sao.
- Chỉ làm đúng phạm vi task; không tự refactor hoặc thêm tính năng ngoài yêu cầu. Thấy vấn đề ngoài phạm vi thì ghi chú để tôi quyết định.
- Trước khi báo hoàn thành: chạy build/test liên quan và báo kết quả thật, kể cả khi lỗi.
- Hỏi trước khi: thêm dependency lớn, thay đổi schema database, git push, chạy lệnh tác động lên AWS hoặc xóa dữ liệu.
- CLAUDE.md được cập nhật dần. Khi chốt một quyết định, tạo thư mục/module mới hoặc thiết lập lệnh build/test, đề xuất sửa CLAUDE.md ngay trong bước đó và chờ tôi đồng ý: chuyển câu hỏi đã chốt sang "Quyết định đã chốt", cập nhật cây thư mục và lệnh thường dùng.
- Khi task chạm tới một mục trong "Câu hỏi mở", hỏi tôi để chốt trước khi viết code.

## Bảo mật
- Không commit secrets. Backend dùng biến môi trường (.env, kèm .env.example); Android đặt API key trong local.properties, không đưa vào source code. Bảo đảm .gitignore bao các file này.
- Mật khẩu lưu dạng hash; JWT secret lấy từ biến môi trường.
- RDS chỉ nhận kết nối từ EC2 backend; IAM và Security Groups theo least privilege.

## Quy tắc nghiệp vụ
- Mọi địa điểm gợi ý đều có giá trong dữ liệu, kèm price_source (partner_api / published / community / google_api / estimated) và tên nhà cung cấp. Nhãn Chính thức: partner_api (đối tác thật), published (giá công bố, nhóm nhập). Còn lại, kể cả giá mẫu của đối tác, là Ước tính (dấu ~). `community` (giá người dùng đóng góp) để hướng phát triển, bản nộp không có giá thuộc nguồn này.
  - Vé tham quan: Klook/GetYourGuide API. Lưu trú: Agoda API. Khi chưa có đối tác: vé lấy giá mẫu trong danh mục; khách sạn là khách sạn thật từ Google Places, giá một đêm ước tính theo price_level (nguồn estimated, có dấu ~).
  - Quán ăn và địa điểm còn lại: priceRange (Google Places API New) → ước tính theo price_level bằng bảng quy đổi VND.
  - Người dùng không phải nhập giá. Đóng góp giá để hướng phát triển. Khi chưa có API key đối tác, dùng dữ liệu mẫu qua cùng lớp nguồn giá.
- Hiển thị giá: danh sách địa điểm (Trang chủ, tìm kiếm, nhận diện) không hiện giá. Giá hiện ở Chi tiết địa điểm, Bình chọn, Lộ trình và Kết quả tối ưu, luôn kèm nguồn; giá không phải giá vé chính thức có dấu ~.
- Budget = 0 vẫn phải sinh được lộ trình: chỉ chọn địa điểm có estimated_cost = 0.
- Lộ trình trả về chi phí từng điểm, tổng dồn (running total) và số tiền còn lại so với ngân sách.
- Ngân sách gồm vé, ăn uống, lưu trú và di chuyển. Chi phí di chuyển do người dùng nhập hoặc app ước tính từ bảng giá tham khảo; không gọi API của hãng xe.
- Lộ trình nhóm: mỗi thành viên tự nhập ngân sách gồm khoản chung và chi riêng. Khoản chung công khai cho cả nhóm; chi riêng chỉ người đó (và thuật toán) thấy; cả nhóm thấy phần chi của từng người.
- Lưu trú: app gợi ý 3 khách sạn hợp ngân sách (rẻ nhất, cân bằng, gần lộ trình nhất) hoặc "Tự lo chỗ ở". Tiền phòng tính vào khoản chung hoặc chi riêng và trừ khỏi ngân sách trước, phần còn lại dành cho các điểm. Trong nhóm, tiền phòng chia đều cho người ở chung phòng. Tiền phòng chỉ tính 0đ khi người dùng chọn "Tự lo chỗ ở".
- Chế độ offline (hướng phát triển, chưa làm trong bản nộp): phát hiện mất mạng thì báo cho người dùng, hiển thị lộ trình lưu trong Room, bản đồ dùng cache sẵn của Google Maps SDK. Không có chức năng tải bản đồ; các tính năng cần mạng bị khóa kèm giải thích.
- Lập lộ trình theo mô hình Team Orienteering Problem with Time Windows nhiều ngày: mỗi ngày là một tuyến từ chỗ ở tới chỗ ở; cả nhóm đi cùng nhau.
  - Ràng buộc cứng: khung giờ của ngày, giờ mở cửa, 10 phút nghỉ giữa hai điểm, ngân sách từng người (mức cao của khoảng giá), điểm phải có (điểm Bắt buộc, bữa trưa và bữa tối).
  - Điểm số theo từng người từ phiếu: Muốn đi +1, Bình thường 0, Không muốn −1. Mục tiêu: tối đa mức hài lòng của người thấp nhất; bằng nhau thì xét tổng mức hài lòng.
  - Thuật toán: Iterated Local Search (Vansteenwegen và cộng sự, 2009). Bước chèn: chèn điểm có tỉ lệ điểm số / thời gian thêm vào tốt nhất, chỉ khi lịch còn hợp lệ (tiền là ràng buộc, không nằm trong tỉ lệ). Bước lắc: gỡ vài điểm liên tiếp trong mỗi ngày rồi chèn lại. Lặp tới khi nhiều vòng không cải thiện hoặc hết thời gian cho phép.
  - Output kèm chi phí từng điểm, tổng dồn và cách chia.
- Đánh giá thuật toán: so sánh Greedy thuần (vòng chèn đầu tiên của ILS), ILS đầy đủ, và lời giải tối ưu trên instance nhỏ (vét cạn bằng TypeScript, cho cùng kết quả với ILP, thay OR-Tools để không thêm Python; `npm run bench:planner`, kết quả ở [docs/algorithm.md](docs/algorithm.md)). Metric: tổng mức hài lòng, độ lệch ngân sách, Jain's Fairness Index, thời gian chạy.

## Quyết định đã chốt
- 2026-10-17: Backend dùng NestJS (bản mô tả để ngỏ Express hoặc NestJS).
- 2026-10-17: Tên app là TripFair.
- 2026-10-17 (sửa 2026-12-02): Xác minh khi đăng ký và quên mật khẩu dùng OTP 6 số, chỉ gửi qua email.
- 2026-10-17: Giao diện app bằng tiếng Việt.
- 2026-10-17: Backend phát triển và chạy trên máy trước, lên AWS sau.
- 2026-10-17: Giữ lộ trình cá nhân và lộ trình tự thiết kế như bản mô tả.
- 2026-10-17 (sửa 2026-11-29): Ngân sách tính cả chi phí di chuyển: người dùng nhập, hoặc app ước tính từ bảng giá tham khảo; không gọi API của hãng xe.
- 2026-10-17: Không tải bản đồ offline (Google Maps SDK không hỗ trợ); chế độ offline theo quy tắc nghiệp vụ ở trên.
- 2026-10-18 (sửa 2026-11-29, 2026-12-03): Đóng góp giá để hướng phát triển, không có trong bản nộp. Khi làm: giá đóng góp chỉ thành Chính thức khi có ít nhất 3 người khác nhau, trong 90 ngày, chênh nhau không quá 10%.
- 2026-10-18: Thêm lưu trú (khách sạn qua Agoda) vào app và vào ngân sách.
- 2026-10-18 (sửa 2026-12-03): Nguồn giá vé gồm Klook và GetYourGuide; dùng dữ liệu mẫu khi chưa được duyệt đối tác. Tiqets để hướng phát triển (cần khoảng 200 đơn mỗi tháng mới được duyệt API).
- 2026-10-18: Giá chỉ hiện ở Chi tiết địa điểm, Bình chọn, Lộ trình và Kết quả tối ưu.
- 2026-10-18: Backend dùng NestJS 12 (ESM) trên Node.js 24 LTS; test bằng Vitest, lint bằng oxlint.
- 2026-10-18: ORM là Prisma 7.10.1 (ghim phiên bản) với adapter MariaDB; database MySQL 8.4 LTS, trên máy chạy bằng Docker Compose (`backend/docker-compose.yml`).
- 2026-10-19: App Android: package com.tripfair.app, minSdk 26, compileSdk/targetSdk 37; AGP 9.4.1 (Kotlin tích hợp, 2.2.10), Gradle 9.6.0, Compose BOM 2026.09.00 (Material 3).
- 2026-10-19: Giao diện có chế độ sáng (theo Figma) và tối (tự thiết kế từ màu Figma, đạt WCAG AA), theo cài đặt của điện thoại; không dùng màu động Material You. Font Inter đóng gói trong app (file biến thiên, giấy phép OFL).
- 2026-10-20: Điều hướng Android dùng Navigation 3 (1.2.0) + kotlinx-serialization. Icon lấy từ Figma (bộ Lucide) chuyển sang VectorDrawable, không dùng thư viện icon. Màn hình làm theo Figma với dữ liệu mẫu trước, nối backend sau.
- 2026-10-21: Android dùng ViewModel (lifecycle 2.11.0) và repository; dữ liệu mẫu qua repository giả lập trong bộ nhớ cho tới khi nối backend; unit test bằng JUnit 4.
- 2026-11-04: Thiết kế database ở [docs/database.md](docs/database.md); bảng được tạo dần theo từng module backend. Tiền lưu bằng số nguyên VND theo người; thuật toán dùng price_max khi điểm có khoảng giá. Đánh giá địa điểm lấy từ Google Places (không có bảng reviews). Liên hệ khẩn cấp lưu trên server, Android giữ bản sao để SOS chạy khi mất mạng.
- 2026-11-04: API backend nằm dưới `/api/v1`; lỗi trả dạng `{ statusCode, code, message, details? }` với `code` ổn định để Android xử lý; tài liệu Swagger ở `/docs`. GitHub Actions chạy lint, build, unit test và e2e test cho mọi PR chạm `backend/`.
- 2026-11-04: OTP email gửi qua SMTP (Gmail App Password khi chạy trên máy; đổi nhà cung cấp, vd. Amazon SES, chỉ cần sửa `.env`). Đăng nhập trả access token JWT 15 phút và refresh token 30 ngày (đổi mới mỗi lần dùng); mật khẩu hash bằng scrypt.
- 2026-11-04 (sửa 2026-11-06): Địa điểm lấy từ Google Places (New) làm nguồn chính khi có `GOOGLE_MAPS_API_KEY` (tìm kiếm, gợi ý khi gõ, chi tiết); danh mục riêng của TripFair (dữ liệu mẫu Đà Nẵng, có thời gian ghé và giá) chỉ dùng khi không có khóa (phát triển, test) và không nạp vào production; điểm từ Google chỉ lưu `place_id` (theo điều khoản Google), chi tiết lấy trực tiếp và ghi nguồn "Google Maps".
- 2026-11-04: Giá điểm không có vé đối tác: `priceRange` của Google → loại điểm thường miễn phí (bãi biển, công viên, chùa, cầu…) = 0đ ước tính → bảng quy đổi theo price_level → mức mặc định theo nhóm. Điểm nằm trong khu có bán vé (vd. Le Jardin trong Bà Nà Hills) dùng giá vé của khu; trong lộ trình tính 0đ nếu vé khu đã có trong lộ trình.
- 2026-11-05: Dữ liệu người dùng thật chỉ nằm trên AWS (RDS); database trên máy chỉ dùng để phát triển và chạy test. Làm B1–B4 trước A8. Backend đóng gói thành hai image Docker: API và migration (`backend/Dockerfile`).
- 2026-11-10: Bản đồ trong app dùng Google Maps SDK qua maps-compose 8.3.1 (bản mới nhất còn build bằng Kotlin 2.3, đọc được bởi Kotlin 2.2.10 của dự án) và vị trí qua play-services-location 21.4.0. Khóa Android đặt trong `android/local.properties` (`MAPS_API_KEY`), khóa server trong `backend/.env` (`GOOGLE_MAPS_API_KEY`); hai khóa tách riêng và giới hạn theo đúng API.
- 2026-11-10 (sửa 2026-11-18): Cả nhóm cùng phát triển và sửa app, nên app (kể cả bản debug) mặc định gọi server chung trên EC2 qua HTTPS (`https://3-24-16-117.sslip.io/api/v1/`), không cần backend trên máy hay `adb reverse`; bản debug không còn cho phép HTTP. Server chung hiện cũng là production (dữ liệu thử lẫn dữ liệu thật); khi có người dùng thật thì tách thêm server staging cho nhóm. Không chạy backend hay MySQL trên máy cá nhân: thay đổi backend đi qua nhánh và PR, được CI kiểm tra (lint, build, unit test và e2e test với MySQL trong GitHub Actions), merge vào `main` rồi mới deploy lên server chung; không sửa code trực tiếp trên server. Khóa Google server chỉ giới hạn theo IP của EC2.
- 2026-11-10: SOS gửi tin bằng cách mở ứng dụng tin nhắn của máy với người nhận và nội dung (tên, liên kết bản đồ, tọa độ) soạn sẵn, không dùng `SmsManager`: Android 17 từ chối app không phải ứng dụng SMS dù đã cấp quyền `SEND_SMS`, và cách này không cần quyền nào.
- 2026-11-10: Nhận diện ảnh chụp bằng ứng dụng camera của máy hoặc chọn bằng bộ chọn ảnh của hệ thống (không cần quyền camera, không thêm CameraX), rồi gửi lên `POST /places/recognize`.

- 2026-11-11: Thêm đăng nhập bằng Google (backend xong 2026-11-12 với `POST /auth/google` và biến `GOOGLE_CLIENT_ID`; Android chưa làm): backend nhận Google ID token và tự xác minh; bảng `users` thêm cột `google_sub`, `password_hash` cho phép trống (tài khoản chỉ dùng Google). Email Google trùng tài khoản đã có thì gộp vào tài khoản đó (Google đã xác minh email). Android dùng Credential Manager (androidx.credentials, credentials-play-services-auth, googleid). Làm trên nhánh và PR riêng. (Sửa 2026-12-02: phần Android để hướng phát triển, không có trong bản nộp.)
- 2026-12-02: Khoảng nghỉ giữa hai điểm là 10 phút, cộng thời gian di chuyển; ngay sau bữa trưa có 60 phút tự do.
- 2026-12-02: OTP chỉ gửi qua email; không làm OTP qua SMS.
- 2026-12-02: Xem lộ trình khi mất mạng (Room) và giao diện offline để hướng phát triển, không có trong bản nộp.
- 2026-12-02: Bản demo dùng dữ liệu thật (Google Places, Routes, giá công bố nhập tay), demo tại Huế; dữ liệu mẫu Đà Nẵng chỉ dùng để đối chiếu dạng dữ liệu.
- 2026-12-02: Thuật toán xếp lịch tính thời gian giữa các điểm bằng ước tính đường chim bay × 1,4 ở 25 km/h; lịch đã xếp được tính lại giờ bằng Google Routes `computeRoutes`, một request mỗi ngày. Không dùng Route Matrix.
- 2026-12-02: Thuật toán lập lộ trình là Iterated Local Search (chèn và lắc) với mục tiêu ưu tiên người có mức hài lòng thấp nhất rồi tới tổng; thay cho chuỗi Greedy → Local search → Fairness. Cả nhóm đi cùng nhau, không có "đổi phần tham gia".
- 2026-12-02: Bỏ khung giờ ăn cố định (11:00–13:00, 18:00–20:00). Mỗi ngày vẫn có bữa trưa và bữa tối, mỗi bữa một điểm ăn uống do thuật toán xếp trong khung rộng: bữa trưa bắt đầu trong 10:30–14:00, bữa tối bắt đầu trong 17:30–21:00; khung ngày không phủ tới thì bỏ bữa đó.
- 2026-12-02: Không lưu ảnh người dùng tải lên: bỏ ảnh đại diện (app hiện chữ cái đầu của tên) và ảnh kèm đóng góp giá.
- 2026-12-03: Lập lộ trình chạy ngay trong request của API (ILS có giới hạn thời gian, khoảng 1–2 giây), không qua hàng đợi hay worker riêng.
- 2026-12-03: Không có job nền: bản nộp không có việc nào phải chạy theo giờ.
- 2026-12-03: Dữ liệu nhóm (bình chọn, ngân sách, sổ chi tiêu, lộ trình) tải lại khi mở màn hình hoặc kéo để làm mới; không cập nhật thời gian thực.
- 2026-12-03: Ba mức ngân sách gợi ý: khi chuyến đã có điểm thì tính từ chi phí dự kiến (Tiết kiệm = tiền phòng + di chuyển + bữa ăn mức thấp + điểm Bắt buộc; Vừa = thêm các điểm có người Muốn đi, mức thấp; Thoải mái = mọi điểm ứng viên, mức cao); chưa có điểm thì dùng bảng mức chi tham khảo theo thành phố, mỗi người mỗi ngày, do nhóm nhập.
- 2026-12-03: Giữ chi phí gọi Google thấp: field mask nhỏ nhất cho từng màn; danh sách dùng dữ liệu Text Search, chỉ gọi Place Details khi mở chi tiết hoặc lập lộ trình; dùng lại kết quả trong cùng một request; Autocomplete dùng session token; đặt hạn mức theo ngày cho từng API trên Google Cloud (thấp hơn mức miễn phí hằng tháng) và bật cảnh báo ngân sách.
- 2026-12-03: Đóng góp giá (cập nhật giá, chia sẻ giá từ sổ chi tiêu, báo sai) để hướng phát triển; bản nộp còn 11 nhóm chức năng. Nguồn giá trong bản nộp: giá công bố nhập tay → priceRange của Google → bảng quy đổi price_level → Chưa rõ giá.
- 2026-12-03: Bỏ lọc theo điều kiện chung (Ít đi bộ, Có trẻ nhỏ, Có người lớn tuổi, Tránh chỗ đông) ở mô tả nhu cầu: Google không có dữ liệu đủ tin cậy cho các điều kiện này.

## Câu hỏi mở
Mỗi mục ghi rõ cần chốt trước khi làm phần nào. Chưa tới phần đó thì để nguyên.
- [Trip] Lộ trình cá nhân dùng chung pipeline với nhóm (n = 1) hay thuật toán riêng? Đang làm theo phương án tạm chốt (chuyến một mình là nhóm 1 người), chờ xác nhận.
- [Rủi ro] Kiểm tra sớm điều kiện cấp Partner API của Klook, GetYourGuide, Agoda và độ phủ ở Việt Nam. Tất cả đều cần duyệt đối tác; đồ án sinh viên có thể không được duyệt.
- [Camera] Có thêm CameraX (dependency lớn) để có khung ngắm trực tiếp trong app không? Hiện app mở ứng dụng camera của máy để chụp. Chốt khi muốn khung ngắm riêng.

## Ngôn ngữ
- Giải thích bằng tiếng Việt. Code, tên biến, comment và commit message bằng tiếng Anh.
- Tên file, tên nhánh và README bằng tiếng Anh; tài liệu mô tả trong docs/ có thể bằng tiếng Việt.
- README và tài liệu trong repo chỉ chứa nội dung dự án, không đưa nội dung trao đổi với Claude vào.
- Commit message không kèm dòng Co-Authored-By.
