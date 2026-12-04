# Kế Hoạch Phát Triển Ứng Dụng Khóa App Android Siêu Tiết Kiệm Pin (App Locker)

## 1. Mục Tiêu Dự Án
- **Mục đích:** Khóa một số ứng dụng cá nhân (Zalo, Messenger, Photos, Ngân hàng, v.v.).
- **Kích hoạt:** Bắt buộc nhập mật khẩu khi mở app (từ màn hình chính, thanh thông báo Notifications, hoặc menu Đa nhiệm).
- **Mức độ ưu tiên cao nhất:** **Tiết kiệm pin tuyệt đối**, không gây nóng máy, không chạy ngầm polling liên tục.
- **Bảo mật & Lưu trữ:** Hoàn toàn offline, lưu mã PIN trực tiếp trên máy bằng `SharedPreferences` (băm SHA-256).
- **Đầu ra:** File cài đặt APK chạy độc lập.

---

## 2. Giải Pháp Kỹ Thuật Tối Ưu Pin Nhất

### So sánh giải pháp:
| Tiêu chí | Cơ chế Cũ (UsageStatsManager + Polling) | **Cơ chế Đề Xuất (AccessibilityService)** |
| :--- | :--- | :--- |
| **Cách hoạt động** | Chạy vòng lặp nền (100ms - 500ms) kiểm tra app hiện tại | **Event-Driven:** Android OS tự đẩy thông báo khi chuyển app |
| **Tiêu thụ CPU** | Liên tục 3% - 10% (gây ấm máy, hao pin) | **0% khi idle**, chỉ chạy vài mili-giây khi đổi app |
| **Tốc độ phản hồi** | Có thể trễ 0.5s - 1s (lộ nội dung app trước khi khóa) | **Tức thì (0ms)** ngay khi cửa sổ ứng dụng xuất hiện |
| **Bắt qua Notification** | Dễ bị trễ | **Bắt trọn vẹn 100%** cả khi bấm từ thông báo |
| **Hao pin** | Cao | **Cực thấp (gần như tương đương không cài thêm app)** |

### Kiến trúc chi tiết:
1. **`AppLockAccessibilityService`**:
   - Đăng ký lắng nghe sự kiện `AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED`.
   - Khi có sự kiện: lấy `packageName` của app đang mở.
   - Nếu `packageName` nằm trong danh sách cần khóa và chưa được mở khóa: Ngay lập tức mở `LockActivity` đè lên trước.
2. **Quản lý Phiên Mở Khóa (Session Management)**:
   - Khi nhập đúng mật khẩu, lưu `unlockedApp = packageName`. Người dùng có thể dùng app thoải mái mà không bị hỏi lại pass khi đổi trang nội bộ trong app.
   - Lắng nghe `Intent.ACTION_SCREEN_OFF` (khi tắt màn hình) hoặc khi chuyển hẳn sang app khác để **tự động khóa lại**.
3. **Màn hình khóa (`LockActivity`)**:
   - Giao diện bàn phím số (PIN 4-6 số) đơn giản, gọn nhẹ.
   - Chặn nút Back để không thoát ra vào thẳng app đích được (Back sẽ đưa về màn hình chính Home Launcher).

---

## 3. Các Bước Thực Hiện (Roadmap Nhanh Gọn)

### Bước 1: Khởi tạo Project & Cấu hình Gradle
- Ngôn ngữ: **Kotlin**.
- Min SDK: **24** (Android 7.0 trở lên), Target SDK: **34** (Android 14).
- Dependencies tối giản: `androidx.appcompat`, `material`, `constraintlayout`. Không dùng thư viện nặng nề.

### Bước 2: Xây dựng Module Dữ Liệu (Local Storage)
- Tạo `AppPreferences`:
  - Lưu mã PIN (băm SHA-256 để an toàn cơ bản).
  - Lưu danh sách các `packageName` được chọn để khóa (`Set<String>`).

### Bước 3: Xây dựng `AccessibilityService`
- Khai báo service trong `AndroidManifest.xml` với quyền `android.permission.BIND_ACCESSIBILITY_SERVICE`.
- Tạo file cấu hình `res/xml/accessibility_service_config.xml`:
  - `accessibilityEventTypes="typeWindowStateChanged"`
  - `accessibilityFeedbackType="feedbackGeneric"`
  - `canRetrieveWindowContent="false"` (tiết kiệm tài nguyên và bảo vệ quyền riêng tư).

### Bước 4: Xây dựng Màn hình Khóa (`LockActivity`)
- Giao diện nhập PIN đơn giản: 4-6 ô tròn và bàn phím số 0-9.
- Cấu hình thẻ Activity trong Manifest:
  - `launchMode="singleInstance"` hoặc `singleTop`
  - `excludeFromRecents="true"` (không hiển thị trong danh sách đa nhiệm gần đây).
- Logic: Nhập đúng -> `finish()`; Nhấn nút Back -> gọi `goHome()` (về màn hình chính điện thoại).

### Bước 5: Màn hình Quản Lý (`MainActivity`)
- Cài đặt / Đổi mã PIN.
- Danh sách ứng dụng đã cài đặt trên máy kèm icon và công tắc (Switch) để bật/tắt khóa cho từng app.
- Nút hướng dẫn dẫn tắt vào:
  - Cài đặt Trợ năng (Accessibility) để bật quyền cho App Locker.
  - Cài đặt Tối ưu pin (Tắt "Tối ưu pin" / Đặt thành "Không hạn chế" để hệ thống không kill service).

### Bước 6: Build File APK Hoàn Chỉnh
- Chạy lệnh build:
  ```bash
  ./gradlew assembleDebug
  ```
- File APK xuất ra tại: `app/build/outputs/apk/debug/app-debug.apk`.
- Copy trực tiếp vào điện thoại và cài đặt dùng ngay.

---

## 4. Danh Sách Quyền Cần Thiết

Ứng dụng chỉ cần 1 quyền duy nhất trên hệ thống:
1. **Quyền Trợ Năng (Accessibility Service):** Dùng để phát hiện mở app mà không tốn pin.
*(Không cần quyền Internet, không cần quyền đọc bộ nhớ, không cần quyền camera hay danh bạ, tuyệt đối an toàn và nhẹ máy).*

---

## 5. Đánh Giá Độ Tiện Lợi & Tiết Kiệm Pin
- **Không có tiến trình chạy ngầm vô bổ:** Chỉ chạy khi có event đổi màn hình từ Android OS.
- **Không kết nối mạng:** 100% tài nguyên dành cho thiết bị của bạn.
- **Build nhanh, cài đặt ngay:** Không phụ thuộc dịch vụ thứ ba.
