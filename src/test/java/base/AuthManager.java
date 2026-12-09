package base;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import pages.LoginPage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Đăng nhập ĐÚNG 1 LẦN cho cả lần chạy (cả JVM), rồi lưu session (cookie + localStorage)
 * vào file. Mọi test sau đó tạo context mới từ file này nên không phải đăng nhập lại.
 *
 * Lần gọi đầu tiên sẽ đăng nhập; các lần sau (kể cả ở class test khác) dùng lại file.
 * File được ghi đè mỗi lần chạy mới, nên không dùng session cũ.
 */
public final class AuthManager {
    private static final Path STATE_FILE = Paths.get("target", "auth", "storage-state.json");
    private static boolean loggedIn = false;

    private AuthManager() {}

    public static synchronized Path ensureLoggedIn(Browser browser) {
        if (!loggedIn) {
            try {
                Files.createDirectories(STATE_FILE.getParent());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            BrowserContext ctx = browser.newContext();
            try {
                Page page = ctx.newPage();
                new LoginPage(page).login(Config.baseUrl(), Config.username(), Config.password());
                ctx.storageState(new BrowserContext.StorageStateOptions().setPath(STATE_FILE));
            } finally {
                ctx.close();
            }
            loggedIn = true;
            System.out.println("[Auth] Đã đăng nhập 1 lần, lưu session tại " + STATE_FILE);
        }
        return STATE_FILE;
    }
}
