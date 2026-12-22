package com.pragma.archetype.domain.model.standard;

/**
 * A library a standard needs.
 *
 * @param layer      infrastructure or test: the domain has no dependencies
 * @param coordinate {@code group:artifact:version}, or {@code group:artifact}
 *                   when a BOM manages the version
 */
public record StandardDependency(StandardLayer layer, String coordinate) {

  public StandardDependency {
    if (layer == null || layer == StandardLayer.DOMAIN) {
      throw new IllegalArgumentException(
          "Dependency " + coordinate + " needs layer infrastructure or test: the domain has no dependencies");
    }
  }
}
