package fr.cwl.dailysalesreport.config;

import fr.cwl.dailysalesreport.service.SalesReportService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@EnableScheduling
public class SalesReportScheduler {
  private static final Logger LOG = LoggerFactory.getLogger(SalesReportScheduler.class);
  private final SalesReportService service;

  public SalesReportScheduler(SalesReportService service) {
    this.service = service;
  }

  @Scheduled(cron = "${sales.report.cron}", zone = "${sales.report.zone}")
  public void generateDailyReport() throws Exception {
    var result = service.generate(null);
    LOG.info(
        "Rapport du {} - exécution {} - statut {}",
        result.reportDate(),
        result.executionId(),
        result.status());
  }
}
