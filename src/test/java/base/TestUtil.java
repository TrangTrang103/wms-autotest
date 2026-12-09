package base;

public final class TestUtil {
    private TestUtil() {}

    /** Đổi tên test thành tên file an toàn (dùng chung cho trace, screenshot, báo cáo). */
    public static String sanitize(String name) {
        return name.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
