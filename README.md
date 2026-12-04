# 🔒 Khóa Ứng Dụng Android (AndroidLockApp)

Ứng dụng khóa ứng dụng riêng tư gọn nhẹ dành cho Android — **tương thích 100% với mọi App Ngân Hàng tại Việt Nam**, **siêu tiết kiệm pin (0% CPU khi tắt màn hình)**, **100% Offline** và **tự động xóa sạch không để lại dấu vết khi gỡ cài đặt**.

---

## 📥 Tải Về Cài Đặt Ngay (File APK)

Không cần tự build code, bạn có thể tải trực tiếp file cài đặt `.apk` mới nhất (~1.5 MB) tại một trong hai đường dẫn sau trên điện thoại Android:

- 👉 **[Tải trực tiếp từ Releases chính thức (KhoaUngDung-v1.0.apk)](https://github.com/Merlinnnnn/AndroidLockApp/releases/latest/download/KhoaUngDung-v1.0.apk)**
- 👉 **[Tải từ thư mục `/apk` trong Repo](apk/KhoaUngDung-v1.0.apk)**

*(Hỗ trợ mọi dòng máy Android 7.0 trở lên: Samsung, Xiaomi, OPPO, Vivo, Realme, Pixel...)*

---

## ✨ Điểm Nổi Bật Khác Biệt

| Tính năng | Chi tiết kỹ thuật |
| :--- | :--- |
| **🏦 Không bị chặn bởi App Ngân Hàng** | **Hoàn toàn KHÔNG sử dụng Quyền Trợ Năng (`AccessibilityService`)**. Sử dụng cơ chế `UsageStatsManager` hợp chuẩn nên mở Vietcombank, MB Bank, Techcombank, BIDV, MoMo, VNeID... bình thường 100%. |
| **🔋 Siêu tiết kiệm pin & Không nóng máy** | Tự động ngắt vòng kiểm tra hoàn toàn (`0.0% CPU`, không giữ `WakeLock`) ngay khi tắt màn hình. Khi đang mở máy sử dụng, dùng cơ chế nhịp thích ứng siêu nhẹ (`0.0% - 1.0% CPU`). |
| **🔔 Khóa mọi ngả truy cập** | Yêu cầu nhập mã PIN (4–6 chữ số) dù mở ứng dụng từ **Màn hình chính**, **Thanh thông báo (Notifications)** hay **Menu đa nhiệm**. Tự động khóa lại ngay khi thoát ra màn hình chính, chuyển sang app khác hoặc tắt màn hình. |
| **🛡️ 100% Offline & Riêng tư tuyệt đối** | **Không yêu cầu quyền `INTERNET`**, không quảng cáo, không thu thập dữ liệu. Mã PIN được băm một chiều `SHA-256` và lưu cục bộ ngay trên thiết bị của bạn. |
| **🧹 Xóa sạch 100% Data khi gỡ cài đặt** | Đã khóa sao lưu đám mây (`allowBackup="false"`, `hasFragileUserData="false"`). Gỡ app là sạch 100% dấu vết. Ngoài ra tích hợp sẵn nút **"Xóa sạch"** ngay góc phải ứng dụng để hủy data & gỡ cài đặt chỉ bằng 1 chạm. |

---

## 🚀 Hướng Dẫn Sử Dụng Nhanh (Chỉ mất 30 giây)

1. **Cài đặt file `KhoaUngDung-v1.0.apk`** vừa tải về trên điện thoại.
2. Mở ứng dụng **Khóa Ứng Dụng** và đặt **Mã PIN bảo vệ** (từ 4 đến 6 chữ số).
3. Cấp 2 quyền hệ thống theo thanh hướng dẫn ngay trên đầu ứng dụng:
   - **Bước 1:** Bấm `Bật Bước 1` ➔ Gạt bật **Cho phép theo dõi sử dụng (Usage Access)** cho *Khóa Ứng Dụng*.
   - **Bước 2:** Bấm `Bật Bước 2` ➔ Gạt bật **Hiển thị trên ứng dụng khác (Display over other apps)** cho *Khóa Ứng Dụng*.

> [!TIP]
> **Dành cho điện thoại Android 13 / 14 / 15 (không bật chế độ Nhà phát triển):**
> Nếu lần đầu bấm gạt quyền mà máy hiện bảng *"Cài đặt bị hạn chế / Bị từ chối"*, bạn chỉ cần quay lại ứng dụng bấm nút **"Bị báo từ chối? Mở khóa"** ➔ Chạm dấu **`⋮`** ở góc trên bên phải màn hình ➔ Chọn **"Cho phép cài đặt bị hạn chế"** (chỉ mở riêng cho duy nhất app này, các app khác trên máy vẫn được bảo vệ 100%). Sau đó quay lại gạt bật quyền là xong!

4. Gạt công tắc bật khóa ở các ứng dụng riêng tư bạn muốn bảo vệ (Zalo, Messenger, Thư viện ảnh, Facebook...) — **Xong!**

### 🧹 Khi không cần dùng nữa:
- **Cách 1:** Nhấn giữ biểu tượng ứng dụng ngoài màn hình chính ➔ chọn **Gỡ cài đặt (Uninstall)** (Toàn bộ dữ liệu sẽ tự động bị xóa sạch 100%).
- **Cách 2:** Mở ứng dụng ➔ bấm nút **Xóa sạch** ở góc trên bên phải ➔ chọn **Xóa sạch & Gỡ App**.

---

## 🛠️ Hướng Dẫn Tự Build Từ Mã Nguồn

### Yêu cầu:
- **JDK 17** hoặc **JDK 21**
- **Android SDK** (Compile SDK 35)

### Lệnh Build:
```bash
git clone https://github.com/Merlinnnnn/AndroidLockApp.git
cd AndroidLockApp

# Build bản Release tối ưu dung lượng (Windows)
.\gradlew.bat assembleRelease
```

---

## 📂 Cấu Trúc Mã Nguồn Chính

- `app/src/main/java/com/tri/applocker/AppLockMonitorService.kt` — Dịch vụ bảo vệ nền thông minh dùng `UsageStatsManager`, tự ngủ đông `0% CPU` khi tắt màn hình.
- `app/src/main/java/com/tri/applocker/LockActivity.kt` — Màn hình bàn phím số nhập mã PIN tốc độ cao, chặn nút Back.
- `app/src/main/java/com/tri/applocker/MainActivity.kt` — Giao diện quản lý danh sách ứng dụng, nút mở khóa hạn chế 1 chạm, đổi mã PIN và hủy sạch dữ liệu.
- `app/src/main/java/com/tri/applocker/AppPreferences.kt` — Lưu trữ cục bộ mã băm `SHA-256` & hàm quét xóa sạch bộ nhớ nội bộ.
- `app/src/main/java/com/tri/applocker/PermissionHelper.kt` — Kiểm tra quyền `PACKAGE_USAGE_STATS` & `SYSTEM_ALERT_WINDOW`.

---

## 📄 Giấy Phép (License)

Dự án mã nguồn mở phát hành miễn phí cho mục đích cá nhân và cộng đồng (MIT License).
