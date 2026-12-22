package com.pragma.archetype.domain.model.standard;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/** Where a file or dependency of a standard goes, whatever the architecture. */
public enum StandardLayer {
  /** Under the model package, in the module that holds the domain model. */
  DOMAIN,
  /**
   * Under {@code <base>.infrastructure.standards}, in a module adapters can
   * share. The architecture tests know this package.
   */
  INFRASTRUCTURE,
  /** Under the base package, in the tests of the module that runs the application. */
  TEST;

  public static StandardLayer fromValue(String value) {
    for (StandardLayer layer : values()) {
      if (layer.value().equals(value)) {
        return layer;
      }
    }
    throw new IllegalArgumentException("Invalid layer '" + value + "'. Valid values: "
        + Arrays.stream(values()).map(StandardLayer::value).collect(Collectors.joining(", ")));
  }

  public String value() {
    return name().toLowerCase(Locale.ROOT);
  }
}
