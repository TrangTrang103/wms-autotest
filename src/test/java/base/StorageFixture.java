package base;

import com.microsoft.playwright.Page;
import data.StorageSpec;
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
        for (String name : created) {
            try {
                ui.deleteStorage(name);
            } catch (RuntimeException e) {
                System.err.println("[Cleanup] Không xóa được storage " + name + ": " + e.getMessage());
            }
        }
        created.clear();
    }
}
