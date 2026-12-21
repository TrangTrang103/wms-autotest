package pages;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.options.AriaRole;

import java.net.URI;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Màn "Danh sách rack" (/wms/rack), nơi thêm/xóa rack của một storage.
 * Storage không có màn chi tiết riêng: rack được quản lý ở màn này, lọc theo storage.
 *
 * Locator xác nhận trên giao diện thật (12/2026):
 * - Ô lọc là p-autocomplete: searchbox "Chọn storage để tìm kiếm", option dạng "TÊN (MÃ)", gợi ý tải chậm.
 * - Bảng là p-treetable, cột: STT, Mã rack, Tên rack, Tên storage, Order, Mô tả, Thao tác.
 *   Nút thao tác chỉ có icon: pi-plus (thêm rack con), pi-pencil (sửa), pi-trash (xóa).
 * - Bấm nút trên dòng rack còn mở thêm dialog "Chi tiết rack" đè lên dialog khác
 *   (nghi lỗi UI) -> đóng tự động bằng page.addLocatorHandler.
 */
public class RackPage {
    private static final Pattern PAGE_INFO_NUMBERS = Pattern.compile("(\\d+) đến (\\d+) trong tổng số (\\d+)");
    private static final Predicate<Response> RACK_LIST_LOADED =
            r -> r.url().contains("/api/wms/rack/get-list") && r.ok();

    private final Page page;
    private final String rackUrl;

    public RackPage(Page page, String baseUrl) {
        this.page = page;
        this.rackUrl = URI.create(baseUrl).resolve("/wms/rack").toString();
        // Lọc theo tiêu đề vì dialog "Thêm mới rack" dùng chung component; tên nút có ký tự icon
        // phía trước (" Đóng") nên lọc nút theo text.
        Locator rackDetail = page.getByRole(AriaRole.DIALOG)
                .filter(new Locator.FilterOptions().setHasText("Chi tiết rack"));
        page.addLocatorHandler(rackDetail, d -> d.getByRole(AriaRole.BUTTON)
                .filter(new Locator.FilterOptions().setHasText("Đóng")).click());
    }

    // ---------------------------------------------------------------- Danh sách

    /** Mở màn rack và lọc theo storage (tên storage = mã storage với dữ liệu AUTOTEST). */
    public void openForStorage(String storageName) {
        // Chờ danh sách chưa lọc tải xong trước, để response bắt được ở dưới chắc chắn là của lần lọc.
        page.waitForResponse(RACK_LIST_LOADED, () -> page.navigate(rackUrl));
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Danh sách rack")))
                .isVisible();
        page.getByRole(AriaRole.SEARCHBOX, new Page.GetByRoleOptions().setName("Chọn storage để tìm kiếm"))
                .fill(storageName);
        Locator option = page.getByRole(AriaRole.OPTION)
                .filter(new Locator.FilterOptions().setHasText(storageName + " ("))
                .first();
        page.waitForResponse(RACK_LIST_LOADED, option::click);
        waitForFilteredRows(storageName);
    }

    /**
     * Sau khi lọc, bảng và chữ phân trang có thể còn giữ dữ liệu chưa lọc một lúc (ví dụ storage không có rack
     * mà phân trang vẫn ghi "1 đến 40"). Chờ đến khi: tổng số trên phân trang (không hiển thị thì coi là 0) khớp
     * số dòng đang có, và mọi dòng đều thuộc storage đang lọc.
     */
    private void waitForFilteredRows(String storageName) {
        int storageColumn = columnIndex("Tên storage");
        page.waitForCondition(() -> {
            int expected = 0;
            if (pageInfo().count() > 0) {
                var m = PAGE_INFO_NUMBERS.matcher(pageInfo().first().textContent());
                if (m.find() && Integer.parseInt(m.group(3)) > 0) {
                    expected = Integer.parseInt(m.group(2)) - Integer.parseInt(m.group(1)) + 1;
                }
            }
            List<Locator> rows = rackRows().all();
            return rows.size() == expected && rows.stream().allMatch(row ->
                    row.locator("td").nth(storageColumn).innerText().contains(storageName));
        });
    }

    /** Vị trí cột theo tiêu đề (bảng có 1 cột đầu trống cho toggler cây nên không đoán chỉ số). */
    private int columnIndex(String header) {
        List<String> headers = page.locator("rack-management p-treetable thead th").allInnerTexts()
                .stream().map(String::trim).toList();
        int index = headers.indexOf(header);
        if (index < 0) {
            throw new IllegalStateException("Không thấy cột \"" + header + "\", tiêu đề hiện có: " + headers);
        }
        return index;
    }

    private Locator pageInfo() {
        return page.locator("rack-management p-paginator").getByText(PAGE_INFO_NUMBERS);
    }

    /** Dòng dữ liệu rack (có nút xóa), bỏ qua dòng "không có dữ liệu". */
    private Locator rackRows() {
        return page.locator("rack-management p-treetable tbody tr")
                .filter(new Locator.FilterOptions().setHas(page.locator("button:has(.pi-trash)")));
    }

    private int totalRacks() {
        var m = PAGE_INFO_NUMBERS.matcher(pageInfo().textContent());
        return m.find() ? Integer.parseInt(m.group(3)) : 0;
    }

    /** Chữ phân trang cập nhật trước khi bảng vẽ lại: chờ số dòng khớp khoảng đang hiển thị. */
    private void waitForRows() {
        assertThat(pageInfo()).isVisible();
        var m = PAGE_INFO_NUMBERS.matcher(pageInfo().textContent());
        if (!m.find()) {
            return;
        }
        int expected = Integer.parseInt(m.group(3)) == 0
                ? 0 : Integer.parseInt(m.group(2)) - Integer.parseInt(m.group(1)) + 1;
        assertThat(rackRows()).hasCount(expected);
    }

    /** Mã rack (cột "Mã rack") của các dòng đang hiển thị, theo thứ tự trên bảng. */
    public List<String> rackCodes() {
        int codeColumn = columnIndex("Mã rack");
        return rackRows().all().stream()
                .map(row -> row.locator("td").nth(codeColumn).innerText().trim())
                .toList();
    }

    // ---------------------------------------------------------------- Thêm rack

    private Locator addDialog() {
        return page.getByRole(AriaRole.DIALOG, new Page.GetByRoleOptions().setName("Thêm mới rack"));
    }

    /** Thêm rack cấp 1 cho storage đang lọc. */
    public void addRacks(int quantity, int maxTray) {
        page.locator("rack-management")
                .getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Thêm mới")).click();
        saveRacks(quantity, maxTray);
    }

    /** Thêm rack con dưới rack có mã parentCode (nút "+" trên dòng, Rack cha được điền sẵn). */
    public void addChildRacks(String parentCode, int quantity, int maxTray) {
        Locator parent = rackRows().filter(new Locator.FilterOptions().setHas(
                page.getByRole(AriaRole.CELL, new Page.GetByRoleOptions().setName(parentCode).setExact(true))));
        parent.locator("button:has(.pi-plus)").click();
        saveRacks(quantity, maxTray);
    }

    /** Ô số là p-inputnumber: placeholder nằm ở cả wrapper lẫn input bên trong nên lấy theo role textbox. */
    private void saveRacks(int quantity, int maxTray) {
        Locator dialog = addDialog();
        assertThat(dialog).isVisible();
        dialog.getByRole(AriaRole.TEXTBOX, new Locator.GetByRoleOptions().setName("Nhập số lượng rack")).fill(String.valueOf(quantity));
        dialog.getByRole(AriaRole.TEXTBOX, new Locator.GetByRoleOptions().setName("Nhập số tray tối đa")).fill(String.valueOf(maxTray));
        page.waitForResponse(RACK_LIST_LOADED, () -> dialog.getByRole(AriaRole.BUTTON,
                new Locator.GetByRoleOptions().setName("Lưu lại")).click());
        assertThat(page.getByRole(AriaRole.ALERT)
                .filter(new Locator.FilterOptions().setHasText("Thêm mới rack thành công")).last()).isVisible(); // có thể còn toast của lần trước
        assertThat(dialog).isHidden();
        waitForRows();
    }

    // ---------------------------------------------------------------- Xóa rack

    /**
     * Xóa toàn bộ rack của storage (để xóa được storage). Xóa dòng cuối trước
     * để rack con (nếu đang hiển thị) được xóa trước rack cha.
     */
    public void deleteAllRacks(String storageName) {
        openForStorage(storageName);
        while (totalRacks() > 0) {
            Locator row = rackRows().last();
            row.locator("button:has(.pi-trash)").click();

            Locator confirm = page.getByRole(AriaRole.DIALOG, new Page.GetByRoleOptions().setName("Xác nhận"));
            assertThat(confirm).containsText("xóa rack");
            page.waitForResponse(RACK_LIST_LOADED, () -> confirm.getByRole(AriaRole.BUTTON,
                    new Locator.GetByRoleOptions().setName("Có").setExact(true)).click());
            assertThat(page.getByRole(AriaRole.ALERT).filter(new Locator.FilterOptions()
                    .setHasText(Pattern.compile("Xóa rack .* thành công"))).last()).isVisible();
            waitForRows();
        }
    }
}
