package pages;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import data.StorageSpec;
import org.opentest4j.AssertionFailedError;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Màn "Danh sách storage" (/wms/storage) và dialog "Tạo mới storage".
 *
 * Locator xác nhận trên giao diện thật (12/2026):
 * - Trang không có data-testid; label không gắn "for" nên getByLabel không dùng được
 *   -> dùng getByRole / getByPlaceholder, giới hạn trong dialog.
 * - Nút thao tác trên từng dòng chỉ có icon (PrimeIcons): pi-pencil, pi-lock, pi-cog, pi-users,
 *   pi-link, pi-trash. Có dòng thiếu nút nên lọc theo icon, không dùng nth().
 * - Danh sách sắp theo Order, phân trang 40/60/80 dòng, không có ô tìm kiếm.
 */
public class StorageConfigPage {
    private static final String LEVEL_LABEL_PLACEHOLDER = "Label (ví dụ: 'Tủ', 'Ngăn')";
    private static final Pattern PAGE_INFO = Pattern.compile("\\d+ đến \\d+ trong tổng số \\d+");
    private static final Pattern PAGE_INFO_NUMBERS = Pattern.compile("(\\d+) đến (\\d+) trong tổng số (\\d+)");

    private final Page page;
    private final String baseUrl;

    public StorageConfigPage(Page page, String baseUrl) {
        this.page = page;
        this.baseUrl = baseUrl;
    }

    // ---------------------------------------------------------------- Danh sách

    public void openList() {
        page.navigate(baseUrl);
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Danh sách storage")))
                .isVisible();
        assertThat(tableRows().first()).isVisible(); // đợi dữ liệu bảng tải xong
    }

    private Locator tableRows() {
        return page.locator("p-table tbody tr");
    }

    private Locator pageInfo() {
        return page.getByText(PAGE_INFO);
    }

    /** Dòng có ô (cell) trùng đúng tên/mã storage trên trang hiện tại. */
    private Locator rowByName(String name) {
        return page.getByRole(AriaRole.ROW).filter(new Locator.FilterOptions()
                .setHas(page.getByRole(AriaRole.CELL, new Page.GetByRoleOptions().setName(name).setExact(true))));
    }

    /** Chuyển sang 80 dòng/trang (mức lớn nhất) nếu danh sách chưa hiển thị hết. */
    private void showMaxRowsPerPage() {
        String before = pageInfo().textContent();
        var m = PAGE_INFO_NUMBERS.matcher(before);
        if (m.find() && m.group(2).equals(m.group(3))) {
            waitForPageRows();
            return; // đã hiển thị hết
        }
        page.locator("p-paginator p-dropdown").click();
        page.getByRole(AriaRole.OPTION, new Page.GetByRoleOptions().setName("80").setExact(true)).click();
        assertThat(pageInfo()).not().hasText(before);
        waitForPageRows();
    }

    /**
     * Chữ phân trang ("41 đến 77 trong tổng số 77") cập nhật TRƯỚC khi bảng vẽ lại dữ liệu,
     * nên phải chờ số dòng trong tbody khớp với khoảng đang hiển thị rồi mới đếm/tìm dòng.
     */
    private void waitForPageRows() {
        var m = PAGE_INFO_NUMBERS.matcher(pageInfo().textContent());
        if (!m.find() || Integer.parseInt(m.group(3)) == 0) {
            return;
        }
        int expected = Integer.parseInt(m.group(2)) - Integer.parseInt(m.group(1)) + 1;
        assertThat(tableRows()).hasCount(expected);
    }

    /** Tìm dòng storage qua các trang; trả về null nếu không có. Phải gọi sau openList(). */
    private Locator findRow(String name) {
        showMaxRowsPerPage();
        while (true) {
            Locator row = rowByName(name);
            if (row.count() > 0) {
                return row;
            }
            Locator next = page.locator("p-paginator .p-paginator-next");
            if (next.count() == 0 || next.isDisabled()) {
                return null;
            }
            String before = pageInfo().textContent();
            next.click();
            assertThat(pageInfo()).not().hasText(before);
            waitForPageRows();
        }
    }

    public boolean exists(String name) {
        openList();
        return findRow(name) != null;
    }

    // ---------------------------------------------------------------- Dialog tạo mới

    private Locator createDialog() {
        return page.getByRole(AriaRole.DIALOG, new Page.GetByRoleOptions().setName("Tạo mới storage"));
    }

    public void openCreateForm() {
        openList();
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Thêm mới")).click();
        assertThat(createDialog()).isVisible();
    }

    public void fillStorage(StorageSpec spec) {
        Locator dialog = createDialog();
        dialog.getByPlaceholder("Nhập tên storage").fill(spec.name());
        dialog.getByPlaceholder("Nhập mã storage").fill(spec.code());
        selectItemType(spec.itemType());

        for (int level = 1; level <= spec.levelCount(); level++) {
            if (level > 1) {
                addRackLevel();
            }
            rackLabelInput(level).fill(spec.rackLabels().get(level - 1));
            setRackFormat(level, spec.rackFormats().get(level - 1));
        }
        trayLabelInput().fill(spec.trayLabel());
        setTrayFormat(spec.trayFormat());
    }

    /** Chọn item type theo mã, ví dụ "TBI_YTE" khớp option "Thiết bị y tế [TBI_YTE]". */
    public void selectItemType(String itemTypeCode) {
        createDialog().locator("p-dropdown").filter(new Locator.FilterOptions().setHasText("Chọn item type")).click();
        page.getByRole(AriaRole.OPTION)
                .filter(new Locator.FilterOptions().setHasText("[" + itemTypeCode + "]"))
                .click();
    }

    /** Nút "+" cạnh số đếm "Cấu hình rack". */
    public void addRackLevel() {
        int before = rackFormatInputs().count();
        createDialog().locator("button:has(.pi-plus)").click();
        assertThat(rackFormatInputs()).hasCount(before + 1);
    }

    public void setRackFormat(int level, String format) {
        rackFormatInput(level).fill(format);
    }

    public void setTrayFormat(String format) {
        createDialog().getByPlaceholder("Format mã tray").fill(format);
    }

    private Locator rackFormatInputs() {
        return createDialog().getByPlaceholder("Format mã rack");
    }

    private Locator rackFormatInput(int level) {
        return rackFormatInputs().nth(level - 1);
    }

    /** Các ô label nằm theo thứ tự: cấp rack 1..N rồi đến tray. */
    private Locator rackLabelInput(int level) {
        return createDialog().getByPlaceholder(LEVEL_LABEL_PLACEHOLDER).nth(level - 1);
    }

    private Locator trayLabelInput() {
        return createDialog().getByPlaceholder(LEVEL_LABEL_PLACEHOLDER).last();
    }

    public void clickSave() {
        createDialog().getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Lưu lại")).click();
    }

    public void cancel() {
        createDialog().getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Hủy bỏ")).click();
        assertThat(createDialog()).isHidden();
    }

    /*
     * Lỗi FE khi lưu có 2 dạng (do nhiều FE làm nên không thống nhất), xác nhận trên giao diện thật:
     * 1. Dòng báo đỏ dưới input (.p-error), ví dụ:
     *    "Chỉ được nhập số, chữ không dấu, ký tự . - _ và các ký hiệu format hợp lệ!", "Đây là trường bắt buộc!"
     * 2. Popup "Format mã chưa hợp lệ" (vi phạm điều kiện check trùng, nút "Đã hiểu").
     * Cả 2 dạng đều chặn ở FE: không gửi request POST /api/wms/storage.
     */

    /** Dòng báo đỏ dưới input trong form tạo mới. */
    public Locator inlineFieldErrors() {
        return createDialog().locator(".p-error");
    }

    /** Popup "Format mã chưa hợp lệ". Dialog này không có accessible name nên lọc theo nội dung tiêu đề. */
    public Locator formatWarningDialog() {
        return page.getByRole(AriaRole.DIALOG)
                .filter(new Locator.FilterOptions().setHasText("Format mã chưa hợp lệ"));
    }

    /** Lỗi FE chứa messageContains, ở 1 trong 2 dạng: dòng đỏ dưới input HOẶC popup. */
    public Locator feValidationError(String messageContains) {
        Locator.FilterOptions hasMessage = new Locator.FilterOptions().setHasText(messageContains);
        return inlineFieldErrors().filter(hasMessage)
                .or(formatWarningDialog().filter(hasMessage))
                .first();
    }

    /**
     * Khẳng định FE đã chặn với thông báo chứa messageContains, chấp nhận 1 trong 2 dạng
     * (dòng đỏ dưới input hoặc popup). Khi lỗi, liệt kê mọi thông báo đang hiển thị để dễ đối chiếu.
     */
    public void expectFeValidationError(String messageContains) {
        try {
            assertThat(feValidationError(messageContains)).isVisible();
        } catch (AssertionFailedError e) {
            throw new AssertionFailedError("Không thấy lỗi FE (dòng đỏ dưới input hoặc popup) chứa \""
                    + messageContains + "\". Thông báo đang hiển thị: " + visibleMessages(), e);
        }
    }

    /** Mọi thông báo đang hiển thị, có ghi rõ dạng: [Dưới input], [Popup], [Toast]. */
    public List<String> visibleMessages() {
        List<String> messages = new ArrayList<>();
        collectVisibleTexts(inlineFieldErrors(), "[Dưới input] ", messages);
        collectVisibleTexts(formatWarningDialog(), "[Popup] ", messages);
        collectVisibleTexts(page.getByRole(AriaRole.ALERT), "[Toast] ", messages);
        return messages;
    }

    private static void collectVisibleTexts(Locator locator, String prefix, List<String> out) {
        for (Locator item : locator.all()) {
            if (item.isVisible()) {
                out.add(prefix + item.innerText().replaceAll("\\s+", " ").trim());
            }
        }
    }

    public Locator successToast() {
        return page.getByRole(AriaRole.ALERT)
                .filter(new Locator.FilterOptions().setHasText("Thêm mới storage thành công"));
    }

    public void createStorage(StorageSpec spec) {
        openCreateForm();
        fillStorage(spec);
        clickSave();
        assertThat(successToast()).isVisible();
        assertThat(createDialog()).isHidden();
    }

    // ---------------------------------------------------------------- Xóa

    public void deleteStorage(String name) {
        openList();
        Locator row = findRow(name);
        if (row == null) {
            // chưa được tạo (ví dụ test validate báo lỗi) -> không cần xóa
            System.out.println("[Cleanup] Không thấy storage " + name + " trong danh sách, bỏ qua.");
            return;
        }
        row.locator("button:has(.pi-trash)").click();

        Locator confirm = page.getByRole(AriaRole.DIALOG, new Page.GetByRoleOptions().setName("Xác nhận"));
        assertThat(confirm).containsText(name);
        confirm.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Có").setExact(true)).click();

        assertThat(page.getByRole(AriaRole.ALERT)
                .filter(new Locator.FilterOptions().setHasText("Xóa storage thành công"))).isVisible();
        assertThat(rowByName(name)).hasCount(0);
    }

    // ---------------------------------------------------------------- Nhóm B (CHƯA xác minh trên giao diện thật)

    /** TODO: chưa xác minh màn chi tiết storage; hiện bấm vào ô tên trên dòng. */
    public void openStorage(String name) {
        openList();
        Locator row = findRow(name);
        if (row == null) {
            throw new IllegalStateException("Không tìm thấy storage " + name);
        }
        row.getByRole(AriaRole.CELL, new Locator.GetByRoleOptions().setName(name).setExact(true)).first().click();
    }

    /** TODO: chưa xác minh — tên nút "Thêm rack" đang là giả định. */
    public void addRack(String parentCode) {
        if (parentCode != null && !parentCode.isBlank()) {
            page.getByText(parentCode).first().click();
        }
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Thêm rack")).click();
    }

    /** TODO: chưa xác minh — data-testid rack-code-level-N là giả định. */
    public List<String> rackCodes(int level) {
        Locator codes = page.locator("[data-testid='rack-code-level-" + level + "']");
        if (codes.count() > 0) {
            return codes.allTextContents().stream().map(String::trim).filter(s -> !s.isEmpty()).toList();
        }
        return page.getByRole(AriaRole.ROW).allTextContents().stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
