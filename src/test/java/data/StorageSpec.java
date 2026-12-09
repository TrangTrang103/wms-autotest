package data;

import base.Config;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Mô tả 1 storage cần tạo làm tiền điều kiện cho test.
 * Tên và mã luôn dạng AUTOTEST_<timestamp> để (1) không trùng, (2) dễ dọn dẹp.
 *
 * Các trường bắt buộc của form "Tạo mới storage" (xác nhận trên giao diện thật):
 * Tên storage, Mã storage, Item type, Label từng cấp rack, Label tray.
 *
 * @param itemType     mã item type hiển thị trong dropdown, ví dụ "TBI_YTE" (option "Thiết bị y tế [TBI_YTE]")
 * @param rackLabels   label từng cấp rack, cùng số phần tử với rackFormats
 * @param rackFormats  format mã rack từng cấp (cấp 1 ở vị trí 0)
 */
public record StorageSpec(String name,
                          String code,
                          String itemType,
                          List<String> rackLabels,
                          List<String> rackFormats,
                          String trayLabel,
                          String trayFormat) {

    public static final String DEFAULT_RACK_FORMAT = "<levelChar><tt>.<yy>";
    public static final String DEFAULT_TRAY_FORMAT = "<parentCode>-<tt>";
    public static final String DEFAULT_TRAY_LABEL = "Tray";

    public StorageSpec {
        rackLabels = List.copyOf(rackLabels);
        rackFormats = List.copyOf(rackFormats);
        if (rackLabels.size() != rackFormats.size()) {
            throw new IllegalArgumentException("Số label rack (" + rackLabels.size()
                    + ") khác số format rack (" + rackFormats.size() + ")");
        }
    }

    /** Storage mới (tên = mã = AUTOTEST_<timestamp>) với format cho trước, label tự sinh "Cấp N". */
    public static StorageSpec withFormats(List<String> rackFormats, String trayFormat) {
        String name = "AUTOTEST_" + DateTimeFormatter.ofPattern("yyMMddHHmmssSSS").format(LocalDateTime.now());
        List<String> labels = new ArrayList<>();
        for (int level = 1; level <= rackFormats.size(); level++) {
            labels.add("Cấp " + level);
        }
        return new StorageSpec(name, name, Config.itemType(), labels, rackFormats, DEFAULT_TRAY_LABEL, trayFormat);
    }

    /** Storage 1 cấp rack với format mặc định của tài liệu. */
    public static StorageSpec defaults() {
        return withFormats(List.of(DEFAULT_RACK_FORMAT), DEFAULT_TRAY_FORMAT);
    }

    public int levelCount() {
        return rackFormats.size();
    }
}
