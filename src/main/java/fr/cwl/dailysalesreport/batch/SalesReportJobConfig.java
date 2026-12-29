package fr.cwl.dailysalesreport.batch;

import fr.cwl.dailysalesreport.domain.Sale;
import fr.cwl.dailysalesreport.dto.SaleReportDTO;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.database.JpaPagingItemReader;
import org.springframework.batch.infrastructure.item.file.FlatFileItemWriter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
public class SalesReportJobConfig {
  @Bean
  public Job dailySalesReportJob(
      JobRepository jobRepository, Step generateSalesCsvStep, Step generateSalesPdfStep) {
    return new JobBuilder("dailySalesReportJob", jobRepository)
        .start(generateSalesCsvStep)
        .next(generateSalesPdfStep)
        .build();
  }

  @Bean
  public Step generateSalesCsvStep(
      JobRepository jobRepository,
      PlatformTransactionManager transactionManager,
      JpaPagingItemReader<Sale> salesReader,
      SalesReportProcessor processor,
      FlatFileItemWriter<SaleReportDTO> salesWriter) {
    return new StepBuilder("generateSalesCsvStep", jobRepository)
        .<Sale, SaleReportDTO>chunk(100)
        .transactionManager(transactionManager)
        .reader(salesReader)
        .processor(processor)
        .writer(salesWriter)
        .build();
  }

  @Bean
  public Step generateSalesPdfStep(
      JobRepository jobRepository,
      PlatformTransactionManager transactionManager,
      SalesReportSummary salesReportSummary) {
    return new StepBuilder("generateSalesPdfStep", jobRepository)
        .tasklet(salesReportSummary, transactionManager)
        .build();
  }
}
