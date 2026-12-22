package com.pragma.archetype.domain.model.standard;

import java.util.List;

/**
 * A library a standard needs.
 *
 * @param layer      infrastructure or test: the domain has no dependencies
 * @param coordinate {@code group:artifact:version}, or {@code group:artifact}
 *                   when a BOM manages the version
 * @param excludedGroups groups of its transitive libraries to leave out, such
 *                   as one that repeats what the framework already brings
 */
public record StandardDependency(StandardLayer layer, String coordinate, List<String> excludedGroups) {

  public StandardDependency {
    if (layer == null || layer == StandardLayer.DOMAIN) {
      throw new IllegalArgumentException(
          "Dependency " + coordinate + " needs layer infrastructure or test: the domain has no dependencies");
    }
    excludedGroups = List.copyOf(excludedGroups);
    for (String group : excludedGroups) {
      if (!group.matches("[A-Za-z0-9._-]+")) {
        throw new IllegalArgumentException("Invalid group '" + group + "' in excludeGroups of " + coordinate);
      }
    }
  }
}
