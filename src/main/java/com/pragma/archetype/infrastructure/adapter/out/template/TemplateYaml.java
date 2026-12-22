package com.pragma.archetype.infrastructure.adapter.out.template;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.yaml.snakeyaml.Yaml;

import com.pragma.archetype.domain.port.out.TemplateRepository.TemplateNotFoundException;

/** Reads the YAML files of the template repository. */
final class TemplateYaml {

  private TemplateYaml() {
    // Utility class
  }

  /**
   * Reads a YAML map.
   *
   * @throws TemplateNotFoundException if the file is missing or invalid
   */
  static <T> T read(TemplateContentProvider contentProvider, String path, Function<Map<?, ?>, T> parser) {
    try {
      Object data = new Yaml().load(contentProvider.getTemplateContent(path));
      if (!(data instanceof Map<?, ?> map)) {
        throw new IllegalArgumentException("it must be a YAML map");
      }
      return parser.apply(map);
    } catch (RuntimeException e) {
      throw new TemplateNotFoundException("Invalid " + path + " in template repository: " + e.getMessage());
    }
  }

  static List<Map<?, ?>> entries(Map<?, ?> data, String key) {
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

  static List<String> texts(Map<?, ?> entry, String key) {
    Object value = entry.get(key);
    if (value == null) {
      return List.of();
    }
    if (!(value instanceof List<?> list)) {
      throw new IllegalArgumentException("'" + key + "' must be a list");
    }
    return list.stream().map(String::valueOf).toList();
  }

  static String text(Map<?, ?> entry, String key) {
    return entry.get(key) == null ? null : String.valueOf(entry.get(key));
  }
}
