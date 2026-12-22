package com.pragma.archetype.infrastructure.adapter.out.template;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.pragma.archetype.domain.model.standard.StandardSummary;
import com.pragma.archetype.domain.port.out.TemplateRepository.TemplateNotFoundException;

class StandardsLoaderTest {

  private final Map<String, String> templates = new HashMap<>();
  private final TemplateContentProvider provider = new TemplateContentProvider() {
    @Override
    public String getTemplateContent(String templatePath) {
      return templates.get(templatePath);
    }

    @Override
    public boolean templateExists(String templatePath) {
      return templates.containsKey(templatePath);
    }
  };
  private final StandardsLoader loader = new StandardsLoader(provider, new TemplateVersionsLoader(provider));

  @Test
  void listsTheStandardsInTheOrderOfTheIndex() {
    templates.put("standards/index.yml", "standards: [{name: iso20022, description: Messages}, {name: bian}]");

    assertThat(loader.list()).containsExactly(
        new StandardSummary("iso20022", "Messages"), new StandardSummary("bian", ""));
  }

  @Test
  void anEmptyIndexProvidesNoStandards() {
    templates.put("standards/index.yml", "standards: []");
    assertThat(loader.list()).isEmpty();
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', value = {
      "standards: nope             | must be a list",
      "standards: [iso]            | must be a map",
      "standards: [{name: ../out}] | Invalid standard name",
      "[]                          | must be a YAML map" })
  void rejectsAnInvalidIndex(String index, String message) {
    templates.put("standards/index.yml", index);
    assertThatThrownBy(loader::list).isInstanceOf(TemplateNotFoundException.class).hasMessageContaining(message);
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', value = {
      "files: [{source: A.java.ftl, layer: web}]                      | Valid values: domain, infrastructure, test",
      "files: [{source: ../A.java.ftl, layer: domain}]                | Invalid source",
      "files: [{source: A.java.ftl, layer: domain, package: Bad-One}] | Invalid package",
      "dependencies: [{layer: domain, group: g, artifact: a}]         | the domain has no dependencies",
      "dependencies: [{layer: test, group: g}]                        | needs 'group' and 'artifact'",
      "dependencies: [{layer: test, group: g, artifact: a, versionRef: x}] | Unknown versionRef 'x'",
      "dependencies: [{layer: test, group: g, artifact: a, excludeGroups: b}] | 'excludeGroups' must be a list",
      "dependencies: [{layer: test, group: g, artifact: a, excludeGroups: ['b\")']}] | Invalid group" })
  void rejectsAnInvalidDefinition(String definition, String message) {
    templates.put("standards/iso/standard.yml", definition);
    assertThatThrownBy(() -> loader.load("iso")).isInstanceOf(TemplateNotFoundException.class)
        .hasMessageContaining("standards/iso/standard.yml").hasMessageContaining(message);
  }
}
