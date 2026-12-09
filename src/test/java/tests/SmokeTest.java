package tests;

import base.BaseTest;
import org.junit.jupiter.api.Test;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/** Kiểm tra môi trường: Java + Maven + Playwright + browser chạy được. Không cần đăng nhập. */
class SmokeTest extends BaseTest {

    @Override
    protected boolean requiresLogin() {
        return false;
    }

    @Test
    void canOpenBaseUrl() {
        page.navigate(BASE_URL);
        assertThat(page).hasURL(java.util.regex.Pattern.compile(".*"));
        System.out.println("Title: " + page.title());
    }
}
