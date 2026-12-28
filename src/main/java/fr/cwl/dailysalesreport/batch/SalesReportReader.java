package fr.cwl.dailysalesreport.batch;

@Configuration
public class SalesReportReader {

  @Bean
  @StepScope
  public JdbcCursorItemReader<Sale> salesReader(
      DataSource dataSource, @Value("#{jobParameters['reportDate']}") String reportDate) {

    return new JdbcCursorItemReaderBuilder<Sale>()
        .name("salesReader")
        .dataSource(dataSource)
        .sql(
            """
            SELECT
                id,
                product_name,
                amount,
                sale_date,
                customer_name,
                region
            FROM sales
            WHERE sale_date = ?
            ORDER BY id
            """)
        .preparedStatementSetter(ps -> ps.setObject(1, LocalDate.parse(reportDate)))
        .rowMapper((rs, rowNum) ->
            new Sale(
                rs.getInt("id"),
                rs.getString("product_name"),
                rs.getDouble("amount"),
                rs.getObject("sale_date", LocalDate.class),
                rs.getString("customer_name"),
                rs.getString("region")))
        .fetchSize(100)
        .build();
  }
}
