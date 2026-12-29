package fr.cwl.dailysalesreport.web;

import fr.cwl.dailysalesreport.service.SalesReportService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class SalesReportController {
  private final SalesReportService salesReportService;

  @GetMapping("/{id}/download")
  public ResponseEntity<Resource> downloadReport(@PathVariable Long id) throws IOException {
    Resource resource = storageService.loadReport(id);
    String filename = Objects.requireNonNull(resource.getFilename());
    MediaType contentType =
        filename.endsWith(".pdf")
            ? MediaType.APPLICATION_PDF
            : MediaType.parseMediaType("text/csv;charset=UTF-8");

    ContentDisposition disposition =
        ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build();

    return ResponseEntity.ok()
        .contentType(contentType)
        .contentLength(resource.contentLength())
        .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
        .body(resource);
  }

  @PostMapping("/daily-sales")
  public String generateDailySalesReport() throws Exception {
    salesReportService.generateDailySalesReport();
    return "Daily sales report generation started";
  }
}
