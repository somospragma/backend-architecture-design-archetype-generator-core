package com.pragma.archetype.domain.model.bian;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BianCatalogTest {

  private final BianCatalog catalog = new BianCatalog("14.0", List.of(
      domain("CardClearing", "Card Clearing", "Clears card payments", "CardClearingProcedure"),
      domain("PaymentOrder", "Payment Order", "Executes an order", "PaymentOrderProcedure"),
      domain("PaymentOrderInitiation", "Payment Order Initiation", "Captures the payer", "Compliance"),
      domain("Leasing", "Leasing", "Fulfils a lease", "Repayment")));

  @Test
  void searchPutsTheMatchesByNameFirst() {
    assertThat(names(catalog.search("payment")))
        .containsExactly("PaymentOrder", "PaymentOrderInitiation", "CardClearing", "Leasing");
  }

  @Test
  void searchNeedsEveryWordAndIgnoresCaseAndPlurals() {
    assertThat(names(catalog.search("  ORDERS  payments "))).containsExactly("PaymentOrder", "PaymentOrderInitiation");
    assertThat(names(catalog.search("payment compliance"))).containsExactly("PaymentOrderInitiation");
    assertThat(catalog.search("pago")).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = { "PaymentOrder", "paymentorder", "Payment Order", " payment-order " })
  void findsByNameOrTitle(String name) {
    assertThat(catalog.find(name)).map(ServiceDomainSummary::name).contains("PaymentOrder");
  }

  @Test
  void suggestsTheClosestNames() {
    assertThat(catalog.find("PaymentOder")).isEmpty();
    assertThat(catalog.suggestions("PaymentOder")).containsExactly("PaymentOrder");
    assertThat(catalog.suggestions("payment")).containsExactly("PaymentOrder", "PaymentOrderInitiation");
    assertThat(catalog.suggestions("Mortgage")).isEmpty();
    assertThat(catalog.suggestions("--")).isEmpty();
  }

  private static ServiceDomainSummary domain(String name, String title, String description, String aggregate) {
    return new ServiceDomainSummary(name, title, description, List.of(aggregate));
  }

  private static List<String> names(List<ServiceDomainSummary> domains) {
    return domains.stream().map(ServiceDomainSummary::name).toList();
  }
}
