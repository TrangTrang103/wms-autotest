package base;

/** Đọc cấu hình từ biến môi trường. Không hard-code URL/tài khoản trong code. */
public final class Config {
    private Config() {}

    public static String baseUrl() {
        return System.getenv().getOrDefault("BASE_URL", "https://erp.pmr.vn/wms/storage");
    }

    /** Mã item type dùng khi tạo storage (option dạng "Thiết bị y tế [TBI_YTE]"). Ghi đè bằng WMS_ITEM_TYPE. */
    public static String itemType() {
        return System.getenv().getOrDefault("WMS_ITEM_TYPE", "TBI_YTE");
    }

    // Lưu ý: dùng WMS_USERNAME, không dùng USERNAME (trùng biến của Windows)
    public static String username() { return required("WMS_USERNAME"); }
    public static String password() { return required("WMS_PASSWORD"); }

    private static String required(String key) {
        String v = System.getenv(key);
        if (v == null || v.isBlank()) {
            throw new IllegalStateException("Thiếu biến môi trường: " + key);
        }
        return v;
    }
}
