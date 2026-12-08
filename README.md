# TTD Portal — Ứng dụng Android (Native Kotlin + Jetpack Compose)

Ứng dụng Android gốc kết nối trực tiếp với hệ thống **TTD Portal** qua REST JSON (`m/api.php`, `m/mod.php`, `api/tasks.php`, `teams.php?chat_api=1`) và đồng bộ trạng thái liên tục qua `?a=sync` mà **không nhúng WebView**.

## Cấu trúc dự án GitHub
- `.github/workflows/build-apk.yml`: Tự động build `app-debug.apk` và `app-release.apk` trên GitHub Actions.
- `app/`: Mã nguồn Android Native (Kotlin, Jetpack Compose, Retrofit, OkHttp, EncryptedSharedPreferences).
- `server_patch/m/mod/`: Các module mở rộng (`profile.php`, `cal.php`, `lookup.php`, `dangbo.php`, `media.php`, `admin.php`) upload vào `m/mod/` trên máy chủ PHP.
