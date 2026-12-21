package base;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Đọc cấu hình từ biến môi trường. Không hard-code URL/tài khoản trong code.
 * Thứ tự ưu tiên: biến môi trường thật > file .env ở thư mục chạy (gốc project) > giá trị mặc định.
 */
public final class Config {
    private Config() {}

    private static final Map<String, String> DOT_ENV = loadDotEnv(Path.of(".env"));

    public static String baseUrl() {
        return get("BASE_URL", "https://erp.pmr.vn/wms/storage");
    }

    /** Mã item type dùng khi tạo storage (option dạng "Thiết bị y tế [TBI_YTE]"). Ghi đè bằng WMS_ITEM_TYPE. */
    public static String itemType() {
        return get("WMS_ITEM_TYPE", "TBI_YTE");
    }

    // Lưu ý: dùng WMS_USERNAME, không dùng USERNAME (trùng biến của Windows)
    public static String username() { return required("WMS_USERNAME"); }
    public static String password() { return required("WMS_PASSWORD"); }

    /** Lấy giá trị theo thứ tự: biến môi trường > .env > mặc định. Giá trị rỗng coi như chưa khai báo. */
    public static String get(String key, String defaultValue) {
        String v = System.getenv(key);
        if (v == null || v.isBlank()) {
            v = DOT_ENV.get(key);
        }
        return (v == null || v.isBlank()) ? defaultValue : v;
    }

    private static String required(String key) {
        String v = get(key, null);
        if (v == null) {
            throw new IllegalStateException(
                    "Thiếu biến môi trường: " + key + " (khai báo trong .env ở gốc project hoặc export trước khi chạy)");
        }
        return v;
    }

    /** Đọc file .env đơn giản: KEY=VALUE, bỏ dòng trống/#, hỗ trợ tiền tố export và giá trị trong nháy. */
    private static Map<String, String> loadDotEnv(Path file) {
        if (!Files.isRegularFile(file)) {
            return Collections.emptyMap();
        }
        Map<String, String> map = new HashMap<>();
        try {
            for (String raw : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String line = raw.strip();
                if (line.isEmpty() || line.startsWith("#")) continue;
                if (line.startsWith("export ")) line = line.substring(7).strip();
                int eq = line.indexOf('=');
                if (eq <= 0) continue;
                String key = line.substring(0, eq).strip();
                String value = line.substring(eq + 1).strip();
                if (value.length() >= 2
                        && ((value.startsWith("\"") && value.endsWith("\""))
                            || (value.startsWith("'") && value.endsWith("'")))) {
                    value = value.substring(1, value.length() - 1);
                } else {
                    int hash = value.indexOf(" #"); // comment cuối dòng khi không dùng nháy
                    if (hash >= 0) value = value.substring(0, hash).strip();
                }
                map.put(key, value);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Không đọc được file " + file.toAbsolutePath(), e);
        }
        return Collections.unmodifiableMap(map);
    }
}
