# Event Manager Admin Coursework

Nguyễn Phú Lộc — 001548580. Android native bằng Java, package `com.example.eventmanager.admin`.

Mở thư mục này bằng Android Studio hoặc `Mo-du-an-Android-Studio.bat`, dùng Embedded JDK/JBR,
chọn thiết bị Android API 24 trở lên rồi Run.

Các phần đã lập trình: thêm/sửa/xóa sự kiện, trường liên hệ tùy chọn, kiểm tra dữ liệu, chống trùng
tên/ngày, xác nhận trước khi lưu, CRUD session, liên kết bằng khóa ngoại SQLite và xóa liên quan,
đếm session, tìm tên/mô tả/ngày/người tổ chức, upload snapshot HTTPS ở nền, upload sau thay đổi,
và xuất lịch CSV qua trình chọn file Android.

Cloud và Flutter dùng chung giao thức JSON. Xem `../README.md` để ghép nối thiết bị.
Các khóa ghép nối chỉ lưu trong cấu hình riêng của thiết bị, không nằm trong source/APK.

Build: `gradlew.bat :app:assembleDebug :app:testDebugUnitTest --offline --no-daemon`.
Các kiểm tra SQLite trên máy ảo có gói androidTest riêng và dùng database thử riêng.
Không cần cài test APK để sử dụng app.
