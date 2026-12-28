package fr.cwl.dailysalesreport.batch;

import fr.cwl.dailysalesreport.dto.SaleReportDTO;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import org.apache.commons.csv.CSVFormat;
import org.springframework.core.io.FileSystemResource;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.file.FlatFileItemWriter;
import org.springframework.batch.infrastructure.item.file.builder.FlatFileItemWriterBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SalesReportWriter {

  @Bean
  @StepScope
  public FlatFileItemWriter<SaleReportDTO> salesWriter(
      @Value("${sales.report.directory}") String directory,
      @Value("#{jobParameters['timestamp']}") String timestamp)
      throws IOException {

    Path reportDirectory = Path.of(directory);

    Files.createDirectories(reportDirectory);

    String filename = "daily-sales-report_" + timestamp + ".csv";

    Path file = reportDirectory.resolve(filename);

    return new FlatFileItemWriterBuilder<SaleReportDTO>()
        .name("salesWriter")
        .resource(new FileSystemResource(file))
        .encoding(StandardCharsets.UTF_8.name())
        .headerCallback(writer ->
            writer.write("ID;Product Name;Amount;Sale Date;" + "Customer Name;Region;Sales Person"))
        .lineAggregator(this::formatCsvLine)
        .build();
  }

  private String formatCsvLine(SaleReportDTO dto) {

    CSVFormat format = CSVFormat.DEFAULT.builder().setDelimiter(';').setRecordSeparator("").get();

    return format.format(
        dto.getId(),
        dto.getProductName(),
        String.format(Locale.ROOT, "%.2f", dto.getAmount()),
        dto.getSaleDate(),
        dto.getCustomerName(),
        dto.getRegion(),
        dto.getSalesPerson());
  }
}
