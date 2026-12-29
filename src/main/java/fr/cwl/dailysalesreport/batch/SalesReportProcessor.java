package fr.cwl.dailysalesreport.batch;

import fr.cwl.dailysalesreport.domain.Sale;
import fr.cwl.dailysalesreport.dto.SaleReportDTO;
import java.util.Locale;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Component;

@Component
public class SalesReportProcessor implements ItemProcessor<Sale, SaleReportDTO> {

  @Override
  public SaleReportDTO process(Sale sale) {

    String salesPerson = resolveSalesPerson(sale.getRegion());

    return new SaleReportDTO(
        sale.getId(),
        sale.getProductName(),
        sale.getAmount(),
        sale.getSaleDate(),
        sale.getCustomerName(),
        sale.getRegion(),
        salesPerson);
  }

  private String resolveSalesPerson(String region) {

    if (region == null) {
      return "General Sales";
    }

    return switch (region.trim().toLowerCase(Locale.ROOT)) {
      case "north" -> "John Doe";
      case "south" -> "Jane Smith";
      case "east" -> "Mike Johnson";
      case "west" -> "Sarah Williams";
      default -> "General Sales";
    };
  }
}
