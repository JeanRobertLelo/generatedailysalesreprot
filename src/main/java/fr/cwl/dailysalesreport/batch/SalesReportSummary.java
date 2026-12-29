package fr.cwl.dailysalesreport.batch;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import java.io.OutputStream;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@StepScope
public class SalesReportSummary implements Tasklet {

  private final String directory;
  private final String timestamp;
  private final String reportDate;

  public SalesReportSummary(
      @Value("${sales.report.directory}") String directory,
      @Value("#{jobParameters['timestamp']}") String timestamp,
      @Value("#{jobParameters['reportDate']}") String reportDate) {

    this.directory = directory;
    this.timestamp = timestamp;
    this.reportDate = reportDate;
  }

  @Override
  public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext)
      throws Exception {

    String baseName = "daily-sales-report_" + timestamp;

    Path csvPath = Path.of(directory, baseName + ".csv");
    Path pdfPath = Path.of(directory, baseName + ".pdf");

    generatePdf(csvPath, pdfPath);

    return RepeatStatus.FINISHED;
  }

  private void generatePdf(Path csvPath, Path pdfPath) throws Exception {

    Document document = new Document(PageSize.A4.rotate());

    CSVFormat format =
        CSVFormat.DEFAULT.builder().setDelimiter(';').setHeader().setSkipHeaderRecord(true).get();

    try (Reader reader = Files.newBufferedReader(csvPath, StandardCharsets.UTF_8);
        CSVParser parser = format.parse(reader);
        OutputStream output = Files.newOutputStream(pdfPath)) {
      PdfWriter.getInstance(document, output);
      document.open();

      try {
        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18);

        Paragraph title = new Paragraph("DAILY SALES REPORT", titleFont);

        title.setAlignment(Element.ALIGN_CENTER);

        document.add(title);
        document.add(new Paragraph("Date des ventes : " + reportDate));
        document.add(new Paragraph(" "));

        PdfPTable table = new PdfPTable(7);
        table.setWidthPercentage(100);

        table.setWidths(new float[] {1, 3, 2, 2.5f, 3, 2, 3});

        for (String header : parser.getHeaderNames()) {
          table.addCell(header);
        }

        table.setHeaderRows(1);

        BigDecimal total = BigDecimal.ZERO;
        int count = 0;

        for (CSVRecord record : parser) {

          for (String value : record) {
            table.addCell(value);
          }

          total = total.add(new BigDecimal(record.get("Amount")));

          count++;
        }

        document.add(table);

        document.add(new Paragraph(" "));

        document.add(new Paragraph("Nombre de ventes : " + count));

        document.add(new Paragraph("Montant total : " + total.toPlainString()));

      } finally {
        document.close();
      }
    }
  }
}
