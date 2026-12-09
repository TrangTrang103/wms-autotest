package tests;

import base.BaseTest;
import data.StorageSpec;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import pages.StorageConfigPage;

import java.util.ArrayList;
import java.util.List;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Nhóm A: validate format mã rack khi lưu storage (data-driven theo rack-format-cases.csv).
 * Cột id trùng ID trong file Excel test case nên báo cáo đối chiếu được.
 * Lưu ý: thông báo lỗi trong CSV lấy từ tài liệu, cần đối chiếu với thông báo thật của hệ thống.
 */
class RackFormatValidationTest extends BaseTest {

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/rack-format-cases.csv", numLinesToSkip = 1)
    void validateRackFormat(String id, String level1, String level2,
                            String expected, String messageContains) {
        List<String> formats = new ArrayList<>();
        formats.add(level1);
        if (level2 != null && !level2.isBlank()) formats.add(level2);

        StorageSpec spec = StorageSpec.withFormats(formats, StorageSpec.DEFAULT_TRAY_FORMAT);
        storages.track(spec.name()); // luôn đăng ký dọn: nếu hệ thống lỡ lưu format sai thì vẫn được xóa

        StorageConfigPage form = new StorageConfigPage(page, BASE_URL);
        form.openCreateForm();
        form.fillStorage(spec);
        form.clickSave();

        if ("SUCCESS".equals(expected)) {
            assertThat(form.successToast()).isVisible();
        } else {
            // ERROR: FE chặn ở 1 trong 2 dạng (dòng đỏ dưới input hoặc popup) là đạt
            form.expectFeValidationError(messageContains);
        }
    }
}
