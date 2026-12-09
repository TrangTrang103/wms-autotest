package base;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.Tracing;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.extension.AfterTestExecutionCallback;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Lớp nền cho mọi test.
 * - 1 Playwright + 1 Browser cho mỗi class test.
 * - Đăng nhập 1 lần cho cả lần chạy (AuthManager); mỗi test dùng context mới từ session đã lưu.
 * - Chụp màn hình khi test lỗi (target/screenshots), ghi trace (target/traces).
 * - Tự dọn storage tạo trong test (StorageFixture).
 *
 * Biến môi trường: BASE_URL, WMS_USERNAME, WMS_PASSWORD, HEADLESS (false để xem), SLOW_MO.
 */
public abstract class BaseTest {

    protected static Playwright playwright;
    protected static Browser browser;

    protected BrowserContext context;
    protected Page page;
    protected final StorageFixture storages = new StorageFixture();

    protected static final String BASE_URL = Config.baseUrl();

    /** Test nào không cần đăng nhập (ví dụ smoke test) thì override trả về false. */
    protected boolean requiresLogin() {
        return true;
    }

    @RegisterExtension
    AfterTestExecutionCallback screenshotOnFailure = ctx -> {
        if (ctx.getExecutionException().isPresent() && page != null) {
            page.screenshot(new Page.ScreenshotOptions()
                    .setPath(Paths.get("target", "screenshots", TestUtil.sanitize(ctx.getDisplayName()) + ".png"))
                    .setFullPage(true));
        }
    };

    @BeforeAll
    static void launchBrowser() {
        boolean headless = !"false".equalsIgnoreCase(System.getenv("HEADLESS"));
        double slowMo = Double.parseDouble(System.getenv().getOrDefault("SLOW_MO", "0"));

        playwright = Playwright.create();
        browser = playwright.chromium().launch(
                new BrowserType.LaunchOptions().setHeadless(headless).setSlowMo(slowMo));
    }

    @AfterAll
    static void closeBrowser() {
        if (browser != null) browser.close();
        if (playwright != null) playwright.close();
    }

    @BeforeEach
    void createContext() {
        Browser.NewContextOptions options = new Browser.NewContextOptions();
        if (requiresLogin()) {
            Path state = AuthManager.ensureLoggedIn(browser); // chỉ đăng nhập ở lần gọi đầu tiên
            options.setStorageStatePath(state);
        }
        context = browser.newContext(options);
        context.tracing().start(new Tracing.StartOptions()
                .setScreenshots(true).setSnapshots(true).setSources(true));
        page = context.newPage();
        page.setDefaultTimeout(10_000);
    }

    @AfterEach
    void closeContext(TestInfo info) {
        if (context == null) return;
        try {
            storages.cleanup(page); // dọn storage tạo trong test trước khi đóng context
        } finally {
            Path traceFile = Paths.get("target", "traces", TestUtil.sanitize(info.getDisplayName()) + ".zip");
            context.tracing().stop(new Tracing.StopOptions().setPath(traceFile));
            context.close();
        }
    }
}
