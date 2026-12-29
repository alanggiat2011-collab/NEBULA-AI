# BẮT ĐẦU NHANH — NEBULA AI

Bản này đã chuyển lưu trữ tệp sang Supabase Storage. Không cần Cloudflare R2 và không cần tạo thẻ thanh toán cho R2.

## Những phần đã tách

1. **Giải bài tập**: AI Chat, hỏi bằng ảnh, công cụ học tập và nút nổi NEBULA TOUCH riêng.
2. **Lập trình**: tạo website / Android / Python / API, chọn Gemini model được máy chủ cho phép, bật Thinking và xuất ZIP. Không có nút nổi bài tập trong màn hình này.
3. **Đăng nhập Android**: nhập token, liên kết Get Token và tùy chọn Lưu đăng nhập trên thiết bị.
4. **Admin**: trang riêng để quản lý tài khoản, token, GetKey, gói, đơn hàng, model Gemini và Thinking.
5. **GetKey**: trang riêng cho khách hàng nhập mã nhận token; không phải Admin.
6. **Store**: trang giới thiệu gói và tạo đơn hàng. Thanh toán tự động chỉ hoạt động sau khi cấu hình nhà cung cấp thanh toán thật.

## Thứ tự triển khai

1. Supabase: chạy `supabase/schema.sql`; tạo bucket **Private** có tên `nebula-files`.
2. Cloudflare Worker: đặt 5 Secrets `SUPABASE_URL`, `SUPABASE_SECRET_KEY` (hoặc `SUPABASE_SERVICE_ROLE_KEY` cũ), `GEMINI_API_KEY`, `ADMIN_BOOTSTRAP_KEY`, `ADMIN_JWT_SECRET`.
3. GitHub: đưa toàn bộ nội dung phiên bản này lên repository, giữ đúng cấu trúc thư mục.
4. GitHub → Settings → Secrets and variables → Actions: tạo `CLOUDFLARE_API_TOKEN` và `CLOUDFLARE_ACCOUNT_ID` để workflow deploy Worker.
5. Cloudflare Pages: tạo ba project trỏ lần lượt `web/admin`, `web/getkey`, `web/store`.
6. Sửa ba file `config.js` để đặt URL Worker thật; sửa `AppConfig.java` để đặt URL Worker và GetKey thật.
7. Sửa `ALLOWED_ORIGINS` trong `worker/wrangler.toml` thành đúng ba domain Pages; commit để deploy Worker lại.
8. Mở trang Admin, tạo Admin đầu tiên bằng `ADMIN_BOOTSTRAP_KEY`.
9. Trong Admin, cấp tài khoản và token, đồng thời bật quyền Gemini cho cả account và token nếu cần dùng AI.
10. GitHub → Actions → **Build NEBULA Android APK** → Run workflow; tải artifact `nebula-ai-debug-apk` sau khi job xanh.

## Giới hạn cần biết

- Supabase bucket có thể đặt 50 MB nhưng Android/Worker hiện giới hạn **5 MB mỗi tệp**. Đây là giới hạn của luồng gửi tệp hiện tại, không phải giới hạn bucket.
- Worker dùng khóa Supabase Secret ở phía máy chủ. Không đưa khóa này vào Android, website, GitHub hoặc gửi qua chat.
- Danh sách model mặc định được khai báo ở `GEMINI_ALLOWED_MODELS`. Model có thể cần quota/billing khác nhau tùy tài khoản và khu vực.
- Công tắc Thinking trong Admin điều khiển việc gửi mức suy luận `HIGH` tường minh. Một số model vẫn tự suy luận ở mức mặc định ngay cả khi công tắc này tắt.
- Bản ZIP là mã nguồn. APK cần được build bằng workflow GitHub Actions; chưa có APK đã build trong gói này.

## Ghi chú build APK trên điện thoại

Repository gốc chưa có `gradle-wrapper.jar`, nhưng workflow GitHub Actions cài Gradle 7.5.1 trực tiếp. Vì vậy hãy dùng tab Actions để build APK, không cần chạy lệnh `gradlew` trên Android.
