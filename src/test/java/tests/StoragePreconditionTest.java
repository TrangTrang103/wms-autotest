package tests;

import base.BaseTest;
import data.StorageSpec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.StorageConfigPage;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Kiểm tra hạ tầng tiền điều kiện: tạo storage AUTOTEST_<timestamp> và tự dọn sau test. */
class StoragePreconditionTest extends BaseTest {

    @Test
    @DisplayName("Tạo và dọn storage tiền điều kiện")
    void createThenCleanupStorage() {
        StorageSpec spec = storages.create(page, StorageSpec.defaults());

        StorageConfigPage ui = new StorageConfigPage(page, BASE_URL);
        assertTrue(ui.exists(spec.name()), "Storage vừa tạo phải có trong danh sách");

        storages.cleanup(page); // gọi sớm để kiểm tra việc xóa; @AfterEach sẽ không còn gì để dọn
        assertFalse(ui.exists(spec.name()), "Storage phải bị xóa sau cleanup");
    }
}
