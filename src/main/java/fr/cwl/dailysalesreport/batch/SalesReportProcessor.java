package fr.cwl.dailysalesreport.batch;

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
