package fr.cwl.dailysalesreport.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
public class Sale {
  @Id private int id;
  private String productName;
  private Double amount;
  private LocalDate saleDate;
  private String customerName;
  private String region;
}
