package com.pragma.archetype.infrastructure.adapter.out.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.pragma.archetype.domain.model.config.ProjectConfig;
import com.pragma.archetype.domain.model.ddd.AggregateDefinition;
import com.pragma.archetype.domain.model.ddd.BoundedContext;
import com.pragma.archetype.domain.model.entity.EntityField;
import com.pragma.archetype.domain.model.project.ArchitectureType;
import com.pragma.archetype.domain.model.project.Framework;
import com.pragma.archetype.domain.model.project.Paradigm;

class YamlConfigurationAdapterDomainTest {

  private final YamlConfigurationAdapter adapter = new YamlConfigurationAdapter();

  private static ProjectConfig project() {
    return ProjectConfig.builder()
        .name("payments-service").basePackage("co.pagos").architecture(ArchitectureType.HEXAGONAL_SINGLE)
        .paradigm(Paradigm.IMPERATIVE).framework(Framework.SPRING).pluginVersion("1.2.0").build();
  }

  @Test
  void writesAndReadsBoundedContextsAndAggregates(@TempDir Path dir) throws IOException {
    ProjectConfig config = project()
        .withAggregate("payments", new AggregateDefinition("Payment", "UUID",
            List.of(new EntityField("amount", "BigDecimal", false), new EntityField("currency", "String", false))))
        .withAggregate("payments", new AggregateDefinition("Refund", "String", List.of()));

    adapter.writeConfiguration(dir, config);

    assertThat(Files.readString(dir.resolve(".cleanarch.yml")))
        .contains("domain:", "contexts:", "name: payments", "name: Payment", "idType: UUID", "amount:BigDecimal");
    ProjectConfig read = adapter.readConfiguration(dir).orElseThrow();
    assertThat(read.boundedContexts()).extracting(BoundedContext::name).containsExactly("payments");
    AggregateDefinition payment = read.boundedContexts().get(0).findAggregate("Payment").orElseThrow();
    assertThat(payment.idType()).isEqualTo("UUID");
    assertThat(payment.fields()).extracting(f -> f.name() + ":" + f.type())
        .containsExactly("amount:BigDecimal", "currency:String");
    assertThat(read.contextOfAggregate("Refund")).map(BoundedContext::name).hasValue("payments");
  }

  @Test
  void projectsWithoutDomainSectionHaveNoContexts(@TempDir Path dir) {
    adapter.writeConfiguration(dir, project());

    assertThat(adapter.readConfiguration(dir).orElseThrow().boundedContexts()).isEmpty();
  }

  @Test
  void ignoresMalformedDomainEntries(@TempDir Path dir) throws IOException {
    adapter.writeConfiguration(dir, project());
    Files.writeString(dir.resolve(".cleanarch.yml"), """
        domain:
          contexts:
            - aggregates: []
            - name: catalog
              aggregates:
                - idType: Long
                - name: Product
                  fields: [name:String, broken]
        """, java.nio.file.StandardOpenOption.APPEND);

    ProjectConfig read = adapter.readConfiguration(dir).orElseThrow();

    assertThat(read.boundedContexts()).extracting(BoundedContext::name).containsExactly("catalog");
    assertThat(read.boundedContexts().get(0).aggregates()).singleElement()
        .satisfies(a -> assertThat(a.fields()).extracting(EntityField::name).containsExactly("name"));
  }
}
