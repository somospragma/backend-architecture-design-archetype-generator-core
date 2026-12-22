package com.pragma.archetype.infrastructure.adapter.out.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.pragma.archetype.domain.model.config.ProjectConfig;

class YamlConfigurationAdapterStandardsTest {

  private static final String PROJECT = """
      project: {name: payments, basePackage: co.pagos}
      architecture: {type: hexagonal-single, paradigm: imperative, framework: spring}
      """;

  private final YamlConfigurationAdapter adapter = new YamlConfigurationAdapter();

  @TempDir
  Path dir;

  @Test
  void rewritingTheConfigurationKeepsTheSettingsOfEachStandard() throws IOException {
    write(PROJECT + """
        standards:
          bian:
            version: "14.0"
            serviceDomains:
              - name: PaymentOrderInitiation
          iso20022:
          other:
            enabled: false
        """);

    ProjectConfig read = adapter.readConfiguration(dir).orElseThrow();
    assertThat(read.activeStandards()).containsExactly("bian", "iso20022");
    adapter.writeConfiguration(dir, read.withStandard("other"));

    ProjectConfig rewritten = adapter.readConfiguration(dir).orElseThrow();
    assertThat(rewritten.activeStandards()).containsExactly("bian", "iso20022", "other");
    assertThat(rewritten.standards().get("bian")).containsEntry("version", "14.0").containsKey("serviceDomains");
  }

  @Test
  void readsStandardsDeclaredBeforeTheInit() throws IOException {
    assertThat(adapter.readStandards(dir)).isEmpty();
    write("standards:\n  iso20022:\n    enabled: true\n");

    assertThat(adapter.readConfiguration(dir)).isEmpty();
    assertThat(adapter.readStandards(dir)).containsOnlyKeys("iso20022");
  }

  @Test
  void rejectsStandardsThatAreNotMaps() throws IOException {
    write("standards: [iso20022]\n");
    assertThatThrownBy(() -> adapter.readStandards(dir)).hasMessageContaining("'standards' must be a map");
    write("standards:\n  iso20022: true\n");
    assertThatThrownBy(() -> adapter.readStandards(dir)).hasMessageContaining("standards.iso20022");
  }

  private void write(String content) throws IOException {
    Files.writeString(dir.resolve(".cleanarch.yml"), content);
  }
}
