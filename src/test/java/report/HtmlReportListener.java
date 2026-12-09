package report;

import base.Config;
import base.TestUtil;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.engine.support.descriptor.MethodSource;
import org.junit.platform.launcher.TestExecutionListener;
import org.junit.platform.launcher.TestIdentifier;
import org.junit.platform.launcher.TestPlan;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tự sinh báo cáo sau khi chạy xong TOÀN BỘ test (đăng ký qua
 * META-INF/services/org.junit.platform.launcher.TestExecutionListener):
 *   target/reports/test-report.html : báo cáo xem bằng trình duyệt (có link ảnh chụp khi lỗi)
 *   target/reports/test-report.csv  : dữ liệu thô, mở bằng Excel
 */
public class HtmlReportListener implements TestExecutionListener {

    private record Row(String clazz, String name, String status, long millis, String message, String screenshot) {}

    private final List<Row> rows = Collections.synchronizedList(new ArrayList<>());
    private final Map<String, Long> startedAt = new ConcurrentHashMap<>();
    private LocalDateTime runStart;

    @Override
    public void testPlanExecutionStarted(TestPlan testPlan) {
        runStart = LocalDateTime.now();
    }

    @Override
    public void executionStarted(TestIdentifier id) {
        if (id.isTest()) startedAt.put(id.getUniqueId(), System.nanoTime());
    }

    @Override
    public void executionSkipped(TestIdentifier id, String reason) {
        if (id.isTest()) rows.add(new Row(className(id), id.getDisplayName(), "SKIPPED", 0, reason, ""));
    }

    @Override
    public void executionFinished(TestIdentifier id, TestExecutionResult result) {
        if (id.isTest()) {
            long ms = (System.nanoTime() - startedAt.getOrDefault(id.getUniqueId(), System.nanoTime())) / 1_000_000;
            String status = switch (result.getStatus()) {
                case SUCCESSFUL -> "PASS";
                case FAILED -> "FAIL";
                case ABORTED -> "ABORTED";
            };
            String shot = "";
            if (result.getStatus() == TestExecutionResult.Status.FAILED) {
                String file = TestUtil.sanitize(id.getDisplayName()) + ".png";
                if (Files.exists(Paths.get("target", "screenshots", file))) shot = "../screenshots/" + file;
            }
            rows.add(new Row(className(id), id.getDisplayName(), status, ms, message(result), shot));
        } else if (result.getStatus() == TestExecutionResult.Status.FAILED) {
            // Lỗi ở cấp class (ví dụ @BeforeAll hoặc đăng nhập lỗi): không để biến mất khỏi báo cáo
            rows.add(new Row(className(id), "(lỗi khởi tạo) " + id.getDisplayName(), "FAIL", 0, message(result), ""));
        }
    }

    @Override
    public void testPlanExecutionFinished(TestPlan testPlan) {
        try {
            Path dir = Paths.get("target", "reports");
            Files.createDirectories(dir);
            Files.writeString(dir.resolve("test-report.html"), html(), StandardCharsets.UTF_8);
            Files.writeString(dir.resolve("test-report.csv"), csv(), StandardCharsets.UTF_8);
            System.out.println("[Report] " + dir.resolve("test-report.html").toAbsolutePath());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // ---------- helpers ----------
    private static String className(TestIdentifier id) {
        return id.getSource().filter(s -> s instanceof MethodSource)
                .map(s -> ((MethodSource) s).getClassName()).orElse("")
                .replaceAll("^.*\\.", "");
    }

    private static String message(TestExecutionResult r) {
        return r.getThrowable().map(t -> t.getClass().getSimpleName() + ": " + t.getMessage()).orElse("");
    }

    private long count(String status) {
        return rows.stream().filter(r -> r.status().equals(status)).count();
    }

    private String html() {
        long total = rows.size();
        long pass = count("PASS");
        Duration d = Duration.between(runStart, LocalDateTime.now());
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html lang=\"vi\"><head><meta charset=\"UTF-8\"><title>Báo cáo test WMS</title><style>")
          .append("body{font-family:Arial,sans-serif;margin:24px;color:#222}")
          .append("table{border-collapse:collapse;width:100%}th,td{border:1px solid #ccc;padding:6px 8px;font-size:13px;text-align:left;vertical-align:top}")
          .append("th{background:#1f3864;color:#fff}.PASS{background:#c6efce}.FAIL{background:#ffc7ce}.SKIPPED{background:#eee}.ABORTED{background:#ffeb9c}")
          .append(".sum span{display:inline-block;margin-right:18px;font-weight:bold}</style></head><body>")
          .append("<h2>Báo cáo kiểm thử tự động - Module Quản lý kho (WMS)</h2>")
          .append("<p>Môi trường: ").append(esc(Config.baseUrl()))
          .append(" | Bắt đầu: ").append(runStart.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")))
          .append(" | Thời gian chạy: ").append(d.toMinutes()).append(" phút ").append(d.toSecondsPart()).append(" giây</p>")
          .append("<p class=\"sum\"><span>Tổng: ").append(total).append("</span>")
          .append("<span style=\"color:#2e7d32\">Pass: ").append(pass).append("</span>")
          .append("<span style=\"color:#c62828\">Fail: ").append(count("FAIL")).append("</span>")
          .append("<span style=\"color:#666\">Skipped: ").append(count("SKIPPED")).append("</span>")
          .append("<span>Tỷ lệ Pass: ").append(total == 0 ? "0" : String.format("%.1f", pass * 100.0 / total)).append("%</span></p>")
          .append("<table><tr><th>Class</th><th>Test (ID)</th><th>Kết quả</th><th>Thời gian (ms)</th><th>Thông báo lỗi / lý do bỏ qua</th><th>Ảnh chụp</th></tr>");
        List<Row> sorted = new ArrayList<>(rows);
        sorted.sort((a, b) -> (a.clazz() + a.name()).compareTo(b.clazz() + b.name()));
        for (Row r : sorted) {
            sb.append("<tr><td>").append(esc(r.clazz())).append("</td><td>").append(esc(r.name()))
              .append("</td><td class=\"").append(r.status()).append("\">").append(r.status())
              .append("</td><td>").append(r.millis()).append("</td><td>").append(esc(r.message())).append("</td><td>")
              .append(r.screenshot().isEmpty() ? "" : "<a href=\"" + r.screenshot() + "\">Xem ảnh</a>")
              .append("</td></tr>");
        }
        return sb.append("</table></body></html>").toString();
    }

    private String csv() {
        StringBuilder sb = new StringBuilder("\uFEFFClass,Test,Result,Millis,Message\n");
        for (Row r : rows) {
            sb.append(q(r.clazz())).append(',').append(q(r.name())).append(',').append(r.status()).append(',')
              .append(r.millis()).append(',').append(q(r.message())).append('\n');
        }
        return sb.toString();
    }

    private static String q(String s) {
        return "\"" + s.replace("\"", "\"\"").replace("\n", " ") + "\"";
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
    }
}
