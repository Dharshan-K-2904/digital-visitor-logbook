package com.visitorlogbook;

import com.visitorlogbook.model.VisitRequest;
import com.visitorlogbook.strategy.CsvReportStrategy;
import com.visitorlogbook.strategy.ReportContext;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class ReportExportTest {

    @Test
    void csvQuotesFieldsAndNeutralizesSpreadsheetFormulas() {
        VisitRequest request = new VisitRequest();
        request.setId(7L);
        request.setVisitorName("=2+2");
        request.setHostName("Host, One");
        request.setPurpose("Line one\nLine two");
        request.setVisitDate(java.time.LocalDate.of(2030, 1, 15));
        request.setStatus("PENDING");

        String report = new String(
                new CsvReportStrategy().generateReport(List.of(request)),
                StandardCharsets.UTF_8);

        assertThat(report).contains("\"'=2+2\"");
        assertThat(report).contains("\"Host, One\"");
        assertThat(report).contains("\"Line one\nLine two\"");
        assertThat(report).contains("\r\n");
    }

    @Test
    void unsupportedExportFormatsAreRejected() {
        ReportContext reports = new ReportContext(List.of(new CsvReportStrategy()));
        assertThat(reports.availableFormats()).containsExactly("csv");
        assertThatIllegalArgumentException().isThrownBy(() -> reports.generate("pdf", List.of()));
    }
}
