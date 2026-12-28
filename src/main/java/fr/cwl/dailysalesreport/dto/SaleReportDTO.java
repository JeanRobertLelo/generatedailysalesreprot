package fr.cwl.dailysalesreport.dto;

import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SaleReportDTO {
  private int id;
  private String productName;
  private Double amount;
  private LocalDate saleDate;
  private String customerName;
  private String region;
  private String salesPerson;
}
