# NEBULA AI — ghi chú bản cập nhật

## Đã thực hiện

- Bỏ Cloudflare R2 binding và chuyển upload/download/xóa tệp sang Supabase Storage bucket private `nebula-files`.
- Hỗ trợ Supabase Secret API key `sb_secret_`; vẫn tương thích `SUPABASE_SERVICE_ROLE_KEY` cũ.
- Giữ quyền truy cập tệp qua Worker, phân vùng object theo account ID; không công khai bucket.
- Tách khu vực Android **Giải bài tập** và **Lập trình**; NEBULA TOUCH chỉ dùng cho Giải bài tập.
- Bổ sung giao diện Coding workspace, chọn model Gemini từ danh sách cho phép, tạo mã nguồn nhiều tệp và xuất ZIP.
- Bổ sung cấu hình model mặc định và Thinking ON/OFF do Admin quản lý.
- Làm mới màn hình đăng nhập Android; thêm Get Token và tùy chọn Lưu đăng nhập.
- Giữ website Admin, GetKey và Token Store riêng biệt, đồng bộ tông tím/xanh ngọc.
- Thêm workflow GitHub Actions để build APK debug khi chỉ có điện thoại.
- Bổ sung hướng dẫn triển khai tiếng Việt trong `README.md` và `docs/START-HERE-VI.md`.

## Các kiểm tra đã chạy

- `node --check` với Worker và JavaScript Admin/GetKey/Store: đạt.
- Parse `wrangler.toml`: đạt.
- Parse Android Manifest và XML resources: đạt.
- Kiểm tra các ID DOM mà JS sử dụng: không thiếu ID.
- Kiểm tra Worker không còn `env.NEBULA_FILES` / R2 binding: đạt.
- Kiểm thử mô phỏng Worker: upload tệp private Supabase Storage trả 200; header `sb_secret_` không bị gửi sai trong Authorization Bearer; endpoint `/ai/models` trả danh sách model.

## Chưa thể xác nhận trong môi trường này

- Chưa chạy build APK thật vì không có Android SDK / Android Gradle toolchain trong môi trường tạo ZIP.
- Chưa deploy lên Cloudflare hoặc GitHub repository của người dùng.
- Chưa thử API Gemini thật bằng API key của người dùng.
- Chưa thử Storage trên Supabase project thật của người dùng.

Dùng GitHub Actions workflow `Build NEBULA Android APK` để build APK; kiểm tra log sau deploy để xác minh các khóa và project thực tế.
