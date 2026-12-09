# Nhật ký làm việc wms-autotest

> Ghi tóm tắt công việc giữa người kiểm thử và Claude Code. Không ghi tài khoản/mật khẩu vào file này.

## 2026-12-09

### Đã làm
- **Đăng nhập** (`pages/LoginPage`): locator `getByPlaceholder("Tên đăng nhập")`, `getByPlaceholder("Mật khẩu").locator("input")`,
  nút "Đăng nhập". Sau khi rời `/login` phải chờ localStorage có `msa-token`, `userPermissions`, `user_info`,
  `userModules` rồi mới lưu storageState, nếu không trang báo "Trang không tồn tại!".
- **Màn Storage** (`pages/StorageConfigPage`): viết lại theo locator thật (dialog "Tạo mới storage", item type,
  các cấp rack, format rack/tray, phân trang 40/60/80, tìm dòng qua nhiều trang, xóa storage).
  - Paginator cập nhật chữ trước khi bảng render lại nên phải chờ số dòng khớp "X đến Y trong tổng số Z".
- **`data/StorageSpec`**: record gồm tên/mã `AUTOTEST_<yyMMddHHmmssSSS>`, item type (`WMS_ITEM_TYPE`, mặc định `TBI_YTE`),
  label + format từng cấp rack, label + format tray.
- **Lỗi FE khi validate format** có 2 dạng (do nhiều FE code khác nhau):
  1. Dòng đỏ dưới input (`.p-error`).
  2. Popup "Format mã chưa hợp lệ" (dialog không có accessible name, lọc theo text).
  Hàm `expectFeValidationError(message)` cho case ERROR pass nếu có 1 trong 2 dạng. Lỗi BE sẽ là toast.
- **Nhóm A** (`RackFormatValidationTest` + `rack-format-cases.csv`): 6/6 pass.
  - A12: sửa CSV theo câu thật "Chỉ được nhập số, chữ không dấu, ký tự . - _ và các ký hiệu format hợp lệ!"
    (message có dấu phẩy phải đặt trong ngoặc kép, JUnit 5.11 bỏ qua cột thừa mà không báo lỗi).
- Thêm `LoginAndOpenStorageTest`, `StoragePreconditionTest`.

### Quyết định / quy ước đã chốt
- Claude phải hỏi ý kiến trước khi sửa bất kỳ file nào trong project.
- Kết quả case ERROR chỉ cần FE chặn bằng 1 trong 2 dạng (dòng đỏ hoặc popup).

### Khám phá màn Rack (cho nhóm B)
- Storage không có màn chi tiết. Rack quản lý ở `/wms/rack` (heading "Danh sách rack").
- Lọc: `getByRole(SEARCHBOX, "Chọn storage để tìm kiếm")` → chọn `OPTION "<tên> (<mã>)"` (gợi ý tải chậm).
- Nút "Thêm mới" → dialog "Thêm mới rack": Rack cha (`p-treeselect[formcontrolname=parentRack]`),
  `getByPlaceholder("Nhập số lượng rack")`, `getByPlaceholder("Nhập số tray tối đa")`, "Lưu lại".
  Toast "Thêm mới rack thành công.". API `POST /api/wms/rack/batch-create`.
- Bảng `p-treetable`: STT, Mã rack, Tên rack, Tên storage, Order, Mô tả, Thao tác (`.pi-plus`, `.pi-pencil`, `.pi-trash`).
- Đã xác nhận tay: format `<levelChar><tt>.<yy>` + thêm 2 rack → `A01.26`, `A02.26` (khớp kỳ vọng B01).
- Lưu ý:
  - Storage còn rack thì không xóa được ("Không thể xóa storage đang được sử dụng trong rack.") → cleanup phải xóa rack trước.
  - Bấm nút trên dòng rack cũng mở dialog "Chi tiết rack" đè lên hộp xác nhận → phải bấm "Đóng" trước (nghi lỗi UI, cần báo dev).

### Nhóm B: kết quả và lưu ý khi code
- Toàn bộ project: 10/10 pass (A01, A03, A06, A07, A12, A33, B01, login, tiền điều kiện, smoke).
- Ô số (p-inputnumber) có placeholder ở cả wrapper lẫn input -> lấy theo role textbox.
- Bảng rack có 1 cột đầu trống (toggler cây) -> tìm cột "Mã rack" theo tiêu đề.
- Dialog "Thêm mới rack" dùng chung component với "Chi tiết rack" -> bộ tự đóng lọc theo tiêu đề
  "Chi tiết rack"; tên nút là " Đóng" (có ký tự icon) nên lọc theo text.

### Việc còn dở
- [x] Tạo `pages/RackPage` (openForStorage, addRacks, addChildRacks, rackCodes, deleteAllRacks). `addChildRacks` chưa có test dùng.
- [x] Bỏ `openStorage` / `addRack` / `rackCodes` (đoán sai) khỏi `StorageConfigPage`.
- [x] `StorageFixture.cleanup`: xóa rack trước khi xóa storage.
- [x] Sửa B01 (`RackCodeGenerationTest`) dùng `RackPage`; chốt thêm 2 lần, mỗi lần 1 rack (kiểm tra đánh số nối tiếp).
- [x] Đẩy repo lên GitHub: https://github.com/TrangTrang103/wms-autotest (public, theo lựa chọn của người dùng).
