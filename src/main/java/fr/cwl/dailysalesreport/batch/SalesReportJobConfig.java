package fr.cwl.dailysalesreport.batch;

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
      JdbcCursorItemReader<Sale> salesReader,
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
