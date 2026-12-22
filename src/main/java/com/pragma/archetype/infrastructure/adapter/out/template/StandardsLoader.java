package com.pragma.archetype.infrastructure.adapter.out.template;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.yaml.snakeyaml.Yaml;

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
  private final Yaml yaml = new Yaml();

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
    return read(INDEX_PATH, data -> {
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
    return read("standards/" + name + "/standard.yml", data -> {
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

  private <T> T read(String path, Function<Map<?, ?>, T> parser) {
    try {
      Object data = yaml.load(contentProvider.getTemplateContent(path));
      if (!(data instanceof Map<?, ?> map)) {
        throw new IllegalArgumentException("it must be a YAML map");
      }
      return parser.apply(map);
    } catch (RuntimeException e) {
      throw new TemplateNotFoundException("Invalid " + path + " in template repository: " + e.getMessage());
    }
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

  private static List<Map<?, ?>> entries(Map<?, ?> data, String key) {
    Object value = data.get(key);
    if (value == null) {
      return List.of();
    }
    if (!(value instanceof List<?> list)) {
      throw new IllegalArgumentException("'" + key + "' must be a list");
    }
    List<Map<?, ?>> result = new ArrayList<>();
    for (Object item : list) {
      if (!(item instanceof Map<?, ?> map)) {
        throw new IllegalArgumentException("Each entry of '" + key + "' must be a map");
      }
      result.add(map);
    }
    return result;
  }

  private static List<String> texts(Map<?, ?> entry, String key) {
    Object value = entry.get(key);
    if (value == null) {
      return List.of();
    }
    if (!(value instanceof List<?> list)) {
      throw new IllegalArgumentException("'" + key + "' must be a list");
    }
    return list.stream().map(String::valueOf).toList();
  }

  private static String text(Map<?, ?> entry, String key) {
    return entry.get(key) == null ? null : String.valueOf(entry.get(key));
  }
}
