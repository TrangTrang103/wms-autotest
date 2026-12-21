package base;

import com.microsoft.playwright.Page;
import data.StorageSpec;
import pages.RackPage;
import pages.StorageConfigPage;

import java.util.ArrayList;
import java.util.List;

/**
 * Tạo storage làm tiền điều kiện và tự dọn sau mỗi test.
 * Mọi storage đã tạo (hoặc có nguy cơ đã tạo) đều được đăng ký để xóa ở cuối test.
 */
public class StorageFixture {
    private final List<String> created = new ArrayList<>();

    /** Tạo storage qua UI rồi đăng ký dọn dẹp. */
    public StorageSpec create(Page page, StorageSpec spec) {
        track(spec.name());                   // đăng ký trước để lỗi giữa chừng vẫn được dọn
        new StorageConfigPage(page, Config.baseUrl()).createStorage(spec);
        return spec;
    }

    /** Đăng ký 1 storage cần dọn (dùng khi chính test là bước tạo storage). */
    public void track(String storageName) {
        created.add(storageName);
    }

    public void cleanup(Page page) {
        StorageConfigPage ui = new StorageConfigPage(page, Config.baseUrl());
        RackPage racks = new RackPage(page, Config.baseUrl());
        for (String name : created) {
            try {
                if (!ui.exists(name)) {
                    // chưa được tạo (ví dụ test validate báo lỗi) -> không cần xóa
                    System.out.println("[Cleanup] Không thấy storage " + name + " trong danh sách, bỏ qua.");
                    continue;
                }
                // Storage còn rack thì không xóa được ("Không thể xóa storage đang được sử dụng trong rack.")
                racks.deleteAllRacks(name);
                ui.deleteStorage(name);
            } catch (RuntimeException | AssertionError e) {
                // Assertion của Playwright ném AssertionFailedError (là Error): chỉ ghi log, không làm fail test
                System.err.println("[Cleanup] Không xóa được storage " + name + ": " + e.getMessage());
            }
        }
        created.clear();
    }
}
