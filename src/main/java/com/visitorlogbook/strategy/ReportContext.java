package com.visitorlogbook.strategy;

import com.visitorlogbook.model.VisitRequest;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.Locale;

/**
 * ReportContext – Strategy Pattern: Context class.
 *
 * Holds all registered {@link ReportStrategy} implementations and selects
 * the correct one at runtime based on a format string.
 * No caller needs to know which concrete strategy is used (OCP, DIP).
 *
 * To add a new format (e.g. XML):
 *  1. Implement {@link ReportStrategy}.
 *  2. Annotate it with {@code @Component}.
 *  Spring auto-registers it here — zero changes to existing code.
 *
 * Design Patterns:
 *  - Strategy : runtime selection of report-generation algorithm.
 *
 * Design Principles:
 *  - Open/Closed          : new formats → new class; this class unchanged.
 *  - Dependency Inversion : depends on the {@link ReportStrategy} abstraction.
 *  - Single Responsibility: only responsible for strategy selection/dispatch.
 */
@Component
public class ReportContext {

    /** Registry: format key → strategy instance. */
    private final Map<String, ReportStrategy> strategies;

    /**
     * Spring injects ALL {@link ReportStrategy} beans via the List constructor.
     * Each strategy self-declares its format key via {@link ReportStrategy#getFileExtension()}.
     */
    public ReportContext(List<ReportStrategy> strategyList) {
        this.strategies = strategyList.stream()
                .collect(Collectors.toMap(
                        s -> s.getFileExtension().toLowerCase(Locale.ROOT),
                        Function.identity()
                ));
    }

    /**
     * Generate a report in the requested format.
     *
     * @param format  the file extension key (e.g. {@code "csv"}, {@code "pdf"}).
     *                Defaults to CSV only when omitted.
     * @param records the visit request records to include.
     * @return report bytes ready to stream to the client.
     */
    public byte[] generate(String format, List<VisitRequest> records) {
        return getStrategy(format).generateReport(records);
    }

    /**
     * Return a specific strategy for metadata (MIME type, extension).
     * Rejects unrecognised formats instead of silently returning a different file.
     */
    public ReportStrategy getStrategy(String format) {
        String key = format == null || format.isBlank() ? "csv" : format.trim().toLowerCase(Locale.ROOT);
        ReportStrategy strategy = strategies.get(key);
        if (strategy == null) {
            throw new IllegalArgumentException("Unsupported report format.");
        }
        return strategy;
    }

    /** Return all registered format keys (for UI display). */
    public Set<String> availableFormats() {
        return Set.copyOf(strategies.keySet());
    }
}
