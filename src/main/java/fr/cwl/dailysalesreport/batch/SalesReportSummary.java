package fr.cwl.dailysalesreport.batch;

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
