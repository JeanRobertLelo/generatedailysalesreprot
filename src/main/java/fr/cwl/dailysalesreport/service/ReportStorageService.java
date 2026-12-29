package fr.cwl.dailysalesreport.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReportStorageService {
  private final ReportRepository reportRepository;
  private final ReportAccess reportAccess;
  private final Path directory;

  public ReportStorageService(
      ReportRepository reportRepository,
      ReportAccess reportAccess,
      @Value("${sales.report.directory}") String directory) {
    this.reportRepository = reportRepository;
    this.reportAccess = reportAccess;
    this.directory = Path.of(directory);
  }

  public FileSystemResource loadReport(Long id) throws IOException {
    Report report =
        reportRepository
            .findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

    if (!reportAccess.canRead(report)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }
    if (report.getStatus() != ReportStatus.COMPLETED) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Rapport non terminé");
    }

    try {
      Path base = directory.toRealPath();
      Path file = base.resolve(report.getFilePath()).toRealPath();
      if (!file.startsWith(base)) {
        throw new ResponseStatusException(HttpStatus.FORBIDDEN);
      }
      if (!Files.isRegularFile(file)) {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND);
      }
      return new FileSystemResource(file);
    } catch (NoSuchFileException e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Fichier absent", e);
    } catch (InvalidPathException e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Chemin invalide", e);
    }
  }
}
