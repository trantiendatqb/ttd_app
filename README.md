# TTD Portal – ứng dụng Android

Ứng dụng mở trang `/m` của website TTD Portal, dùng chung CSDL, phiên đăng nhập và giao diện với bản web.
Đồng bộ nền mỗi ~15 phút qua `m/api.php?a=sync` và báo khi có thư / tin nhắn / thông báo mới.

## Lấy file APK (không cần cài gì trên máy tính)
1. Tạo repo mới trên github.com, tải toàn bộ thư mục này lên (giữ nguyên `.github/`).
2. Vào tab **Actions** → **Build APK** → chờ ~3–5 phút (tự chạy sau khi tải lên, hoặc bấm *Run workflow*).
3. Mở lần chạy xong → mục **Artifacts** → tải `TTD-Portal-apk` → giải nén ra `TTD-Portal.apk`.
4. Chép sang điện thoại, bấm cài (cho phép "Cài ứng dụng từ nguồn không xác định" nếu máy hỏi).

Hoặc dùng Android Studio: *File → Open* thư mục này → *Build → Build APK(s)*.

## Dùng
Lần đầu mở app nhập tên miền website (vd. `https://ten-mien.vn`, không cần `/m`), đăng nhập như bình thường.
