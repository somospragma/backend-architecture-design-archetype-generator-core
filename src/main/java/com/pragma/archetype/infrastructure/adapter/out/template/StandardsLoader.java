package com.pragma.archetype.infrastructure.adapter.out.template;

import static com.pragma.archetype.infrastructure.adapter.out.template.TemplateYaml.entries;
import static com.pragma.archetype.infrastructure.adapter.out.template.TemplateYaml.text;
import static com.pragma.archetype.infrastructure.adapter.out.template.TemplateYaml.texts;

import java.util.List;
import java.util.Map;

import com.pragma.archetype.domain.model.standard.StandardDefinition;
import com.pragma.archetype.domain.model.standard.StandardDependency;
import com.pragma.archetype.domain.model.standard.StandardFile;
import com.pragma.archetype.domain.model.standard.StandardLayer;
import com.pragma.archetype.domain.model.standard.StandardSummary;
import com.pragma.archetype.domain.port.out.TemplateRepository.TemplateNotFoundException;

/**
 * Loads the optional standards the template repository provides:
 * {@code standards/index.yml} lists them and
 * {@code standards/<name>/standard.yml} says what each one adds. Templates
 * without the index provide none.
 */
public class StandardsLoader {

  static final String INDEX_PATH = "standards/index.yml";

  private final TemplateContentProvider contentProvider;
  private final TemplateVersionsLoader versionsLoader;

  public StandardsLoader(TemplateContentProvider contentProvider, TemplateVersionsLoader versionsLoader) {
    this.contentProvider = contentProvider;
    this.versionsLoader = versionsLoader;
  }

  /**
   * Standards of the templates, in the order of the index.
   *
   * @throws TemplateNotFoundException if the index is invalid
   */
  public List<StandardSummary> list() {
    if (!contentProvider.templateExists(INDEX_PATH)) {
      return List.of();
    }
    return TemplateYaml.read(contentProvider, INDEX_PATH, data -> {
      if (!(data.get("standards") instanceof List<?>)) {
        throw new IllegalArgumentException("'standards' must be a list");
      }
      return entries(data, "standards").stream()
          .map(entry -> new StandardSummary(text(entry, "name"), text(entry, "description")))
          .toList();
    });
  }

  /**
   * What a standard adds.
   *
   * @throws TemplateNotFoundException if its standard.yml is missing or invalid
   */
  public StandardDefinition load(String name) {
    return TemplateYaml.read(contentProvider, "standards/" + name + "/standard.yml", data -> {
      List<StandardFile> files = entries(data, "files").stream()
          .map(entry -> new StandardFile(text(entry, "source"), StandardLayer.fromValue(text(entry, "layer")),
              text(entry, "package")))
          .toList();
      List<StandardDependency> dependencies = entries(data, "dependencies").stream()
          .map(entry -> new StandardDependency(StandardLayer.fromValue(text(entry, "layer")), coordinate(entry),
              texts(entry, "excludeGroups")))
          .toList();
      return new StandardDefinition(name, files, dependencies);
    });
  }

  private String coordinate(Map<?, ?> entry) {
    String group = text(entry, "group");
    String artifact = text(entry, "artifact");
    if (group == null || artifact == null) {
      throw new IllegalArgumentException("Each dependency needs 'group' and 'artifact'");
    }
    String versionRef = text(entry, "versionRef");
    if (versionRef == null) {
      return group + ":" + artifact;
    }
    return group + ":" + artifact + ":" + versionsLoader.load().library(versionRef)
        .orElseThrow(() -> new IllegalArgumentException(
            "Unknown versionRef '" + versionRef + "': declare it under 'libraries' in versions.yml"));
  }
}
