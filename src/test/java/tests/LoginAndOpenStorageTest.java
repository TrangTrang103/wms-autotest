package tests;

import base.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.StorageConfigPage;

import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Kiểm tra luồng: đăng nhập (1 lần, qua AuthManager trong BaseTest) rồi vào màn Storage.
 * Session đã lưu được dùng lại nên mở BASE_URL (/wms/storage) không còn bị chuyển về /login.
 */
class LoginAndOpenStorageTest extends BaseTest {

    @Test
    @DisplayName("Đăng nhập và mở màn Storage")
    void openStorageAfterLogin() {
        new StorageConfigPage(page, BASE_URL).openList();

        assertThat(page).hasURL(Pattern.compile(".*/wms/storage.*"));
        assertThat(page).not().hasURL(Pattern.compile(".*/login.*"));
    }
}

