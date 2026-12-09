# Quy ước dự án wms-autotest

## Mục tiêu
Tự động hóa kiểm thử module Quản lý kho (WMS), bắt đầu từ màn cấu hình storage:
format mã rack / mã tray (mục 3.2.b của tài liệu).

## Công nghệ
- Java 17, Maven, Playwright Java, JUnit 5 (có @ParameterizedTest).
- Mô hình Page Object: `src/test/java/pages`, test ở `src/test/java/tests`, lớp nền ở `base/BaseTest`.

## Quy tắc viết code
- Locator ưu tiên: getByTestId > getByRole > getByLabel > getByPlaceholder > lọc theo vùng chứa > CSS.
  Không dùng XPath tuyệt đối, không dùng ref `eXX` của MCP trong code.
- Mọi locator và thao tác UI nằm trong Page Object, test chỉ gọi method.
- Test case dạng input/expected đặt trong `src/test/resources/*.csv`, dùng @CsvFileSource.
- Không hard-code URL, tài khoản, mật khẩu. Đọc từ biến môi trường (BASE_URL, ...).
- Dùng assertion của Playwright (`PlaywrightAssertions.assertThat`), không dùng Thread.sleep.
- Case ghi chú "cần BA chốt" thì gắn `@Disabled("Chờ BA chốt: ...")`.
- Mỗi test tự tạo dữ liệu riêng (tên có timestamp), không phụ thuộc test khác.

## Lệnh thường dùng
- Cài trình duyệt cho Playwright (chạy 1 lần khi mới clone hoặc đổi version): `mvn exec:java -e -D exec.mainClass=com.microsoft.playwright.CLI -D exec.args="install"`
- Chạy toàn bộ: `mvn test`
- Chạy 1 class: `mvn test -Dtest=SmokeTest`
- Xem browser: `HEADLESS=false mvn test` (Windows PowerShell: `$env:HEADLESS="false"; mvn test`)

## Khi dùng Playwright MCP
- Chỉ dùng trên môi trường test/UAT, không dùng production.
- MCP dùng để khám phá trang và xác nhận hành vi thật; code chạy regression vẫn là Java.

## YÊU CẦU BẮT BUỘC khi viết và chạy test (AI phải tuân thủ)

1. **Đăng nhập đúng 1 lần cho mỗi lần chạy project**, không đăng nhập lại ở từng test method.
   - Dùng `base/AuthManager.ensureLoggedIn(browser)`: đăng nhập lần đầu, lưu session (storageState) vào
     `target/auth/storage-state.json`, các test sau tạo context từ file đó.
   - Mọi test kế thừa `BaseTest` (đã làm sẵn việc này). Không viết thao tác đăng nhập trong test.
2. **Có method đăng nhập**: `pages/LoginPage.login(baseUrl, username, password)`.
   - Tài khoản đọc từ biến môi trường `WMS_USERNAME`, `WMS_PASSWORD` (qua `base/Config`). Không hard-code,
     không ghi mật khẩu vào code, CLAUDE.md hay chat.
3. **Tiền điều kiện tạo Storage**:
   - Test cần storage thì tạo bằng `storages.create(page, StorageSpec...)` (hoặc `storages.track(name)` khi
     chính test là bước tạo storage). Tên luôn dạng `AUTOTEST_<timestamp>`.
   - Storage tạo trong test được tự xóa sau test (`StorageFixture.cleanup`). Không dùng chung storage giữa các test.
   - Nhóm A (validate format) tạo storage ngay trong test; nhóm B (sinh mã) tạo storage rồi thêm rack.
4. **Báo cáo sau khi chạy toàn bộ project**: tự sinh bởi `report/HtmlReportListener` (đã đăng ký qua
   META-INF/services), gồm `target/reports/test-report.html` và `test-report.csv`. Test lỗi có ảnh chụp ở
   `target/screenshots/` và trace ở `target/traces/`. Không tắt hoặc bỏ listener này.
5. ID hiển thị của test phải trùng ID trong file Excel test case (A01, B19...): dùng
   `@ParameterizedTest(name = "{0}")` với cột id đầu tiên của CSV, hoặc `@DisplayName("B01")`.

## Biến môi trường
BASE_URL, WMS_USERNAME, WMS_PASSWORD, HEADLESS (false để xem trình duyệt), SLOW_MO.
