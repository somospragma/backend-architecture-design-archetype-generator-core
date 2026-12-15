package com.pragma.archetype.domain.model.ddd;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.pragma.archetype.domain.model.config.ProjectConfig;
import com.pragma.archetype.domain.model.project.ArchitectureType;
import com.pragma.archetype.domain.model.project.Framework;
import com.pragma.archetype.domain.model.project.Paradigm;

class DomainPackagesTest {

  @Test
  void packagesFollowContextAndAggregate() {
    assertThat(DomainPackages.aggregatePackage("a.domain.model", "catalog", "ProductLine"))
        .isEqualTo("a.domain.model.catalog.productline");
    assertThat(DomainPackages.sharedPackage("a.domain.model")).isEqualTo("a.domain.model.shared");
  }

  @Test
  void defaultContextComesFromTheProjectName() {
    assertThat(DomainPackages.defaultContext("payments-service")).isEqualTo("payments");
    assertThat(DomainPackages.defaultContext("Order_API")).isEqualTo("order");
    assertThat(DomainPackages.defaultContext("ms")).isEqualTo("core");
    assertThat(DomainPackages.defaultContext("2fa-ms")).isEqualTo("core");
  }

  @Test
  void contextNamesAreOneLowercaseSegmentOtherThanShared() {
    assertThat(DomainPackages.isValidContextName("catalog")).isTrue();
    assertThat(DomainPackages.isValidContextName("Catalog")).isFalse();
    assertThat(DomainPackages.isValidContextName("shared")).isFalse();
    assertThat(DomainPackages.isValidContextName("a.b")).isFalse();
  }

  @Test
  void projectConfigDeclaresAggregatesPerContext() {
    ProjectConfig config = ProjectConfig.builder()
        .name("p").basePackage("a.b").architecture(ArchitectureType.HEXAGONAL_SINGLE)
        .paradigm(Paradigm.IMPERATIVE).framework(Framework.SPRING).build()
        .withAggregate("catalog", new AggregateDefinition("Product", null, null))
        .withAggregate("catalog", new AggregateDefinition("Category", "Long", List.of()))
        .withAggregate("billing", new AggregateDefinition("Invoice", "UUID", List.of()))
        .withAggregate("catalog", new AggregateDefinition("Product", "UUID", List.of()));

    assertThat(config.boundedContexts()).extracting(BoundedContext::name).containsExactly("catalog", "billing");
    assertThat(config.contextOfAggregate("Invoice")).map(BoundedContext::name).hasValue("billing");
    assertThat(config.boundedContexts().get(0).aggregates()).extracting(AggregateDefinition::name)
        .containsExactly("Category", "Product");
    assertThat(config.boundedContexts().get(0).findAggregate("Product")).map(AggregateDefinition::idType).hasValue("UUID");
    assertThat(config.contextOfAggregate("Missing")).isEmpty();
  }
}
