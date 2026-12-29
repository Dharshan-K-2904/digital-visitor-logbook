package com.visitorlogbook.strategy;

import com.visitorlogbook.model.VisitRequest;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

/**
 * CsvReportStrategy – Strategy Pattern: generates comma-separated value reports.
 *
 * This is a concrete strategy; {@link ReportContext} selects it when the
 * requested format is {@code "csv"}.  The controller never references this
 * class directly (Dependency Inversion Principle).
 *
 * Design Patterns:
 *  - Strategy : concrete algorithm for CSV report generation.
 *
 * Design Principles:
 *  - SRP : only responsible for CSV formatting logic.
 *  - OCP : new column requirements → subclass or new strategy; this is stable.
 */
@Component
public class CsvReportStrategy implements ReportStrategy {

    private static final String HEADER =
            "ID,Visitor Name,Host Name,Status,Purpose,Visit Date,Check In,Check Out,Duration (min)\n";

    @Override
    public byte[] generateReport(List<VisitRequest> requests) {
        Objects.requireNonNull(requests, "requests");
        StringBuilder sb = new StringBuilder(HEADER.replace("\n", "\r\n"));
        for (VisitRequest r : requests) {
            sb.append(row(Objects.requireNonNull(r, "visit request"))).append("\r\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Override public String getFileExtension() { return "csv"; }
    @Override public String getMimeType()       { return "text/csv"; }

    // ── Internal helpers ──────────────────────────────────────────────────────

    private String row(VisitRequest r) {
        return String.join(",",
                escape(safe(r.getId())),
                escape(r.getVisitorName()),
                escape(r.getHostName()),
                escape(r.getStatus()),
                escape(r.getPurpose()),
                escape(safe(r.getVisitDate())),
                escape(safe(r.getCheckIn())),
                escape(safe(r.getCheckOut())),
                escape(safe(r.getDurationMinutes())));
    }

    private String escape(String v) {
        if (v == null) return "";
        String value = v;
        int firstNonWhitespace = 0;
        while (firstNonWhitespace < value.length() && value.charAt(firstNonWhitespace) <= ' ') {
            firstNonWhitespace++;
        }
        if (firstNonWhitespace < value.length()
                && "=+-@".indexOf(value.charAt(firstNonWhitespace)) >= 0) {
            value = "'" + value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private String safe(Object v) { return v == null ? "" : v.toString(); }
}
