package pages;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

/**
 * Màn hình đăng nhập (https://erp.pmr.vn/login - redirect từ /wms/storage).
 * Locators lấy từ giao diện thật:
 * - Ô tên đăng nhập: input placeholder "Tên đăng nhập" (formcontrolname="email").
 * - Ô mật khẩu: input#password. Lưu ý getByPlaceholder("Mật khẩu") khớp cả wrapper
 *   <p-password> nên phải scope vào input bên trong.
 * - Nút đăng nhập: button tên "Đăng nhập".
 */
public class LoginPage {
    private final Page page;

    public LoginPage(Page page) {
        this.page = page;
    }

    public void login(String baseUrl, String username, String password) {
        page.navigate(baseUrl);

        page.getByPlaceholder("Tên đăng nhập").fill(username);
        page.getByPlaceholder("Mật khẩu").locator("input").fill(password);
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Đăng nhập")).click();

        // Đăng nhập thành công: rời khỏi /login (chuyển về trang chủ https://erp.pmr.vn/).
        page.waitForURL(url -> !url.contains("login"));

        // Sau khi rời /login, app mới nạp quyền/menu vào localStorage. Phải chờ đủ các khóa này
        // trước khi lưu storageState, nếu không các route module (vd /wms/storage) báo "Trang không tồn tại!".
        page.waitForFunction("keys => keys.every(k => localStorage.getItem(k) !== null)",
                SESSION_KEYS);
    }

    private static final String[] SESSION_KEYS = {"msa-token", "userPermissions", "user_info", "userModules"};
}
