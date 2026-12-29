package fr.cwl.dailysalesreport.service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class SalesReportService {
  private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("ddMMyyyyHHmmss");
  private final JobOperator operator;
  private final Job job;
  private final ZoneId zone;

  public SalesReportService(
      JobOperator operator,
      @Qualifier("dailySalesReportJob") Job job,
      @Value("${sales.report.zone}") String zone) {
    this.operator = operator;
    this.job = job;
    this.zone = ZoneId.of(zone);
  }

  public record Result(long executionId, LocalDate reportDate, String status, String timestamp) {}

  public Result generate(LocalDate requestedDate) throws Exception {
    ZonedDateTime now = ZonedDateTime.now(zone);
    LocalDate date = requestedDate == null ? now.toLocalDate().minusDays(1) : requestedDate;
    String timestamp = now.format(STAMP);

    var parameters =
        new JobParametersBuilder()
            .addString("reportDate", date.toString(), true)
            .addString("timestamp", timestamp, false)
            .toJobParameters();

    JobExecution execution = operator.start(job, parameters);
    return new Result(execution.getId(), date, execution.getStatus().name(), timestamp);
  }

  public void generateDailySalesReport() throws Exception {
    JobParameters jobParameters =
        new JobParametersBuilder()
            .addLong("timestamp", System.currentTimeMillis())
            .toJobParameters();
    // jobLauncher.run(generateSalesReportJob, jobParameters);
  }
}
