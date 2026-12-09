package tests;

import base.BaseTest;
import data.StorageSpec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.StorageConfigPage;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Nhóm B: sinh mã rack. Mỗi test tự tạo storage riêng (tiền điều kiện) và được dọn sau khi chạy. */
class RackCodeGenerationTest extends BaseTest {

    @Test
    @DisplayName("B01")
    void defaultFormat_level1_generatesA01_A02() {
        // Tiền điều kiện: tạo storage với format mặc định
        StorageSpec spec = storages.create(page, StorageSpec.defaults());

        StorageConfigPage ui = new StorageConfigPage(page, BASE_URL);
        ui.openStorage(spec.name());
        ui.addRack(null);
        ui.addRack(null);

        String yy = String.valueOf(LocalDate.now().getYear()).substring(2); // <yy> theo năm hiện tại
        assertEquals(List.of("A01." + yy, "A02." + yy), ui.rackCodes(1));
    }
}
