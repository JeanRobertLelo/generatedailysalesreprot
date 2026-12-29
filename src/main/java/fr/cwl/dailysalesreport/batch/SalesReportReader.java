package fr.cwl.dailysalesreport.batch;

import fr.cwl.dailysalesreport.domain.Sale;
import jakarta.persistence.EntityManagerFactory;
import java.time.LocalDate;
import java.util.Map;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.database.JpaPagingItemReader;
import org.springframework.batch.infrastructure.item.database.builder.JpaPagingItemReaderBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SalesReportReader {
  @Bean
  @StepScope
  public JpaPagingItemReader<Sale> salesReader(
      EntityManagerFactory entityManagerFactory,
      @Value("#{jobParameters['reportDate']}") String reportDate) {

    return new JpaPagingItemReaderBuilder<Sale>()
        .name("salesReader")
        .entityManagerFactory(entityManagerFactory)
        .queryString(
            """
            select s from Sale s
            where s.saleDate = :reportDate
            order by s.id asc
            """)
        .parameterValues(Map.of("reportDate", LocalDate.parse(reportDate)))
        .pageSize(100)
        .saveState(true)
        .build();
  }
}
