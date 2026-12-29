# NEBULA AI 4.1 — Bản đồng bộ Supabase Storage (không cần Cloudflare R2)

> Bắt đầu nhanh: xem [`docs/START-HERE-VI.md`](docs/START-HERE-VI.md) để triển khai theo thứ tự.

Bộ dự án gồm ứng dụng Android, Cloudflare Worker API, Supabase schema và ba website riêng: **Admin**, **GetKey** và **Token Store**. Worker giữ khóa bí mật; Android và các website chỉ gọi API Worker.

## 1. Kiến trúc và phân tách chức năng

- **Android → Giải bài tập:** chat, hỏi bằng ảnh, lịch sử và các công cụ học tập. NEBULA TOUCH là nút nổi chỉ dành cho không gian này.
- **Android → Lập trình:** chọn loại dự án và Gemini model, bật/tắt Thinking, tạo mã nguồn nhiều tệp, lưu ZIP. Không hiển thị/khởi động nút nổi trong không gian lập trình.
- **Đăng nhập Android:** dùng token. Có đường dẫn **Get Token** mở website GetKey và tùy chọn lưu đăng nhập trên thiết bị.
- **Admin:** website độc lập, đăng nhập bằng tài khoản/mật khẩu Admin; không dùng chung màn hình GetKey.
- **GetKey:** website độc lập cho khách hàng nhập mã và nhận token. Không có quyền Admin.
- **Token Store:** website riêng hiển thị gói và tạo đơn hàng; trạng thái thanh toán cần được xác nhận bởi Admin hoặc tích hợp cổng thanh toán thật.
- **File Storage:** Supabase Storage bucket riêng tư `nebula-files`. Không dùng R2 và không cần tạo R2 bucket hay khai báo R2 binding.

## 2. Những điều cần có

1. Tài khoản Supabase và một Project.
2. Tài khoản Cloudflare để chạy Worker và Pages (không cần R2).
3. Repository GitHub và quyền commit mã nguồn.
4. Gemini API key từ Google AI Studio.
5. Android Studio để build APK. Chỉnh sửa website/Worker có thể thao tác trên GitHub bằng điện thoại, nhưng build APK thuận tiện nhất trên máy tính.

Liên kết: [Supabase](https://supabase.com/dashboard) · [Cloudflare](https://dash.cloudflare.com/) · [GitHub](https://github.com/) · [Google AI Studio](https://aistudio.google.com/apikey) · [Android Studio](https://developer.android.com/studio).

## 3. Tạo Supabase từ đầu

### 3.1 Tạo Project

- Supabase Dashboard → **New project**.
- Đặt tên Project, tạo mật khẩu database mạnh và chọn khu vực phù hợp.
- Chờ Project khởi tạo xong.

### 3.2 Tạo bảng dữ liệu

- Vào **SQL Editor → New query**.
- Mở file `supabase/schema.sql` trong repository, sao chép toàn bộ nội dung, dán vào SQL Editor và bấm **Run**.
- Dùng Project mới/đã có schema tương thích. Không xóa hoặc chạy lại schema trên dữ liệu sản xuất nếu chưa backup.

### 3.3 Tạo bucket Storage (không phải R2)

- Mở **Storage → New bucket**.
- Tên: `nebula-files`.
- Chọn **Private bucket** (Public = OFF).
- Có thể đặt giới hạn bucket 50 MB như cấu hình của bạn.
- Worker lưu tệp trong thư mục riêng theo account ID và kiểm tra token trước khi tải xuống.
- Lưu ý: giới hạn upload hiện tại của ứng dụng/API là **5 MB mỗi tệp**. Giới hạn 50 MB ở bucket không tự tăng giới hạn 5 MB này; cần nâng cấp riêng luồng upload Android/Worker nếu thực sự muốn hỗ trợ tệp lớn hơn.

### 3.4 Tạo khóa kết nối server

Supabase → **Project Settings → API Keys**:

- Lấy **Project URL**.
- Ưu tiên tạo/lấy **Secret key** có tiền tố `sb_secret_`.
- Worker cũng chấp nhận khóa `service_role` JWT cũ để tương thích ngược, nhưng khóa mới `sb_secret_` được ưu tiên. Khóa bí mật chỉ được thêm trong Cloudflare Worker Secrets.
- **Tuyệt đối không** đặt secret key trong Android, JavaScript website, GitHub repo, README hay gửi qua chat.

## 4. Cấu hình Cloudflare Worker

### 4.1 Kiểm tra file cấu hình

File `worker/wrangler.toml` đã được đồng bộ:

- không có `[[r2_buckets]]`;
- không có binding `NEBULA_FILES`;
- dùng `SUPABASE_STORAGE_BUCKET = "nebula-files"`;
- có danh sách Gemini model được phép chọn;
- Thinking mặc định ON và có thể bật/tắt trong Admin.

Không tạo R2 bucket. Không cần thẻ thanh toán để cấu hình phần R2 vì hệ thống không dùng R2 nữa.

### 4.2 Thêm Worker Secrets

Cloudflare Dashboard → **Workers & Pages → nebula-ai-api → Settings → Variables and Secrets**. Thêm từng dòng dưới dạng **Secret**, không phải Plaintext Variable:

| Secret name | Giá trị |
|---|---|
| `SUPABASE_URL` | Project URL, ví dụ `https://xxxx.supabase.co` |
| `SUPABASE_SECRET_KEY` | Khóa `sb_secret_...` của Supabase |
| `GEMINI_API_KEY` | Gemini API key |
| `ADMIN_BOOTSTRAP_KEY` | Chuỗi bí mật ngẫu nhiên dài, dùng một lần để tạo Admin đầu tiên |
| `ADMIN_JWT_SECRET` | Chuỗi bí mật ngẫu nhiên khác, dùng ký phiên Admin |

Nếu hiện tại bạn chỉ có khóa cũ `service_role`, có thể tạo Secret `SUPABASE_SERVICE_ROLE_KEY` thay cho `SUPABASE_SECRET_KEY`. Worker ưu tiên `SUPABASE_SECRET_KEY` nếu có cả hai.

**Không đặt giá trị thật trong `wrangler.toml` hoặc GitHub.** `worker/.dev.vars.example` chỉ là mẫu, không được điền secret thật rồi commit.

### 4.3 Cập nhật ALLOWED_ORIGINS

Sau khi triển khai ba trang Cloudflare Pages, thay `ALLOWED_ORIGINS` trong `worker/wrangler.toml` bằng đúng ba URL thực tế, phân tách bằng dấu phẩy:

`https://<admin-pages>.pages.dev,https://<getkey-pages>.pages.dev,https://<store-pages>.pages.dev`

Sau đó deploy Worker lại. Không thêm dấu `/` cuối URL.

### 4.4 Deploy qua GitHub Actions

Workflow `.github/workflows/deploy-worker.yml` deploy khi có commit thay đổi trong `worker/**` trên nhánh `main`. Trong GitHub repository → **Settings → Secrets and variables → Actions**, tạo:

- `CLOUDFLARE_API_TOKEN` — token Cloudflare có quyền deploy Worker cần thiết.
- `CLOUDFLARE_ACCOUNT_ID` — Account ID Cloudflare.

Commit thay đổi trong `worker/`. Mở tab **Actions**, đợi job có dấu xanh. Có thể deploy thủ công từ Cloudflare dashboard hoặc dùng Wrangler trên máy tính nếu không dùng GitHub Actions.

### 4.5 Kiểm tra Worker

Mở `https://<worker-name>.<account>.workers.dev/health`. Kết quả `status: online` chỉ xác nhận Worker đang chạy; vẫn cần đăng nhập và thử Storage/AI để xác nhận các dịch vụ kết nối.

## 5. Cấu hình website Admin, GetKey và Store riêng biệt

Ba website là ba thư mục và ba Pages project độc lập:

| Website | Thư mục gốc | Vai trò |
|---|---|---|
| Admin | `web/admin` | Quản trị tài khoản, token, quyền Gemini, GetKey codes, sản phẩm, đơn hàng, model mặc định và Thinking |
| GetKey | `web/getkey` | Khách hàng nhập mã nhận token, sao chép hoặc tải token |
| Token Store | `web/store` | Khách hàng xem gói và tạo đơn hàng |

Tạo ba project Cloudflare Pages riêng, mỗi project trỏ tới đúng thư mục trên. Đây là website tĩnh HTML/CSS/JS; không cần framework build. Ghi lại ba URL Pages và cập nhật `ALLOWED_ORIGINS` ở Worker.

Trong mỗi file `config.js` (`web/admin/config.js`, `web/getkey/config.js`, `web/store/config.js`), đặt `window.NEBULA_API_BASE` bằng URL Worker thật. Chỉ đặt URL công khai của Worker, không đặt secret.

## 6. Khởi tạo Admin đầu tiên

1. Mở website Admin.
2. Mở phần **Khởi tạo Admin lần đầu**.
3. Nhập đúng `ADMIN_BOOTSTRAP_KEY` đã tạo trong Worker Secrets.
4. Tạo username 3–32 ký tự và mật khẩu tối thiểu 12 ký tự.
5. Sau khi thành công, đăng nhập qua form Admin.
6. Từ Admin, tạo tài khoản, cấp token, đặt thời hạn và bật quyền Gemini cho tài khoản/token khi cần.
7. Trong **Model Gemini mặc định**, chọn model và bật/tắt Thinking. Bấm lưu cấu hình AI.

Admin và GetKey luôn là hai website riêng. Không sử dụng Bootstrap Key thay cho mật khẩu Admin. Sau khi tạo Admin đầu tiên, Bootstrap endpoint tự từ chối tạo thêm Admin.

## 7. Cấu hình Android

Trong `app/src/main/java/com/example/aihomework/AppConfig.java`, thay:

- `WORKER_BASE_URL` bằng URL Worker thật.
- `GETKEY_URL` bằng URL Pages của website GetKey.

Không dán Supabase key hoặc Gemini API key vào Android. Android chỉ gọi Worker.

### Build APK ngay từ GitHub (hữu ích khi chỉ có điện thoại)

Dự án gốc không kèm `gradle-wrapper.jar`; workflow GitHub Actions đã cài Gradle 7.5.1 trực tiếp nên không cần file này để build trên GitHub. Trên điện thoại, hãy dùng GitHub Actions thay vì chạy `gradlew` trong terminal Android.

Workflow `.github/workflows/build-android.yml` đã được thêm. Commit thay đổi vào nhánh `main` (hoặc mở GitHub → Actions → Build NEBULA Android APK → Run workflow). Khi workflow chạy xanh, mở lần chạy đó → **Artifacts** → tải `nebula-ai-debug-apk` để lấy `app-debug.apk`. Workflow dùng JDK 17, Gradle 7.5.1, Android Gradle Plugin 7.4.2, Android SDK 33. Đây là APK debug để kiểm thử; trước khi phân phối rộng rãi nên cấu hình ký APK release bằng keystore riêng và lưu keystore/password trong GitHub Secrets.

### Luồng khách hàng

1. Cài APK và mở NEBULA AI.
2. Nếu chưa có token, bấm **Get Token** để mở website GetKey.
3. Nhập username và mã GetKey được cấp, nhận token.
4. Quay lại Android, dán token.
5. Chọn **Lưu đăng nhập trên thiết bị này** nếu muốn lưu phiên; bỏ chọn để chỉ giữ phiên trong bộ nhớ đến khi đóng tiến trình.
6. Bấm Đăng nhập.

### Hai không gian làm việc

- **Giải bài tập:** có nút nổi NEBULA TOUCH riêng. Android sẽ hỏi quyền “Hiển thị trên ứng dụng khác”; cấp quyền nếu muốn dùng.
- **Lập trình:** chọn Website/Android/Python/API, chọn model Gemini trong danh sách Admin cho phép, bật Thinking HIGH, tạo mã nguồn và dùng **TẢI ZIP** để lưu dự án. Nút nổi bài tập được ẩn trong không gian lập trình.

## 8. Gemini models và Thinking

Danh sách mặc định nằm trong `GEMINI_ALLOWED_MODELS` của `worker/wrangler.toml`. Admin có thể đổi model mặc định và bật/tắt việc gửi mức Thinking HIGH tường minh; người dùng chỉ chọn được model nằm trong danh sách được Worker cho phép. Tài khoản và token đều phải được Admin cấp quyền Gemini. Lưu ý: nhiều model Gemini mới vẫn tự suy luận ở mức mặc định; công tắc này không thể bảo đảm tắt hoàn toàn cơ chế suy luận nền của model. Thinking cao có thể làm tăng thời gian phản hồi và lượng token sử dụng.

Model availability và giới hạn có thể thay đổi theo API key, khu vực, quota và gói Google AI. Nếu model trả lỗi “not found” hoặc “not supported”, Admin cần bỏ model đó khỏi `GEMINI_ALLOWED_MODELS` hoặc chọn model khác được Google AI Studio của bạn hỗ trợ.

## 9. Giới hạn và bảo mật

- Upload hiện tại: tối đa 5 MB/tệp; Supabase bucket đặt 50 MB vẫn không tự thay đổi giới hạn này.
- Bucket `nebula-files` phải để Private. Worker dùng secret key server-side và chỉ truy cập đối tượng sau khi xác thực token.
- Không công khai Supabase secret, Gemini key, `ADMIN_JWT_SECRET` hoặc `ADMIN_BOOTSTRAP_KEY`.
- Token gốc chỉ được trả về lúc phát hành/nhận token; database chỉ giữ hash.
- Lưu token trên thiết bị có nghĩa là người cầm máy có thể mở phiên đó; chỉ bật khi thiết bị cá nhân an toàn.
- Website Store hiện có luồng đơn hàng, nhưng không được coi là đã tích hợp thanh toán tự động nếu chưa cấu hình adapter/webhook của một nhà cung cấp thanh toán thật.
- Trước khi bán dịch vụ, hãy tự kiểm thử cấp token, thu hồi token, hết hạn, quyền Gemini, quota API, chi phí, chính sách hoàn tiền và hỗ trợ khách hàng.

## 10. Kiểm tra cuối cùng

- [ ] Supabase schema đã chạy thành công.
- [ ] Có bucket private `nebula-files`.
- [ ] Worker secrets đủ 5 khóa bắt buộc.
- [ ] `wrangler.toml` không còn R2 binding.
- [ ] GitHub Actions deploy Worker xanh.
- [ ] `/health` trả về online.
- [ ] Ba website Pages chạy và gọi đúng Worker URL.
- [ ] `ALLOWED_ORIGINS` chứa đúng URL Admin/GetKey/Store.
- [ ] Đã khởi tạo Admin đầu tiên.
- [ ] Admin chọn được model và lưu Thinking.
- [ ] Android đặt đúng Worker URL và GetKey URL.
- [ ] Đăng nhập token, GetKey và kiểm tra upload/tải file thành công.
- [ ] Test AI trên cả Giải bài tập và Lập trình; thử xuất ZIP.

Nếu deploy lỗi, mở GitHub → Actions → job màu đỏ → phần log lỗi. Che mọi giá trị secret trước khi gửi ảnh/log để được hỗ trợ.
