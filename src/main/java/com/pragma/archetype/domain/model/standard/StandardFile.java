package com.pragma.archetype.domain.model.standard;

import java.util.Objects;

/**
 * A Java file a standard adds to the project.
 *
 * @param source     template relative to {@code standards/<name>/}, ending in
 *                   {@code .java.ftl}; its file name is the generated class
 * @param layer      where it goes
 * @param subpackage package under the one of the layer, or empty
 */
public record StandardFile(String source, StandardLayer layer, String subpackage) {

  private static final String EXTENSION = ".java.ftl";

  public StandardFile {
    Objects.requireNonNull(layer, "Layer cannot be null");
    if (source == null || !source.matches("[A-Za-z0-9_-]++(/[A-Za-z0-9_-]++)*+\\.java\\.ftl")) {
      throw new IllegalArgumentException("Invalid source '" + source + "': use a relative path ending in " + EXTENSION);
    }
    subpackage = subpackage == null ? "" : subpackage;
    if (!subpackage.isEmpty() && !subpackage.matches("[a-z][a-z0-9_]*+(\\.[a-z][a-z0-9_]*+)*+")) {
      throw new IllegalArgumentException("Invalid package '" + subpackage + "' of " + source);
    }
  }

  /** Name of the generated file: {@code Iban.java} for {@code domain/Iban.java.ftl}. */
  public String fileName() {
    String name = source.substring(source.lastIndexOf('/') + 1);
    return name.substring(0, name.length() - ".ftl".length());
  }

  /** Full package of the file, given the package of its layer. */
  public String packageUnder(String layerPackage) {
    return subpackage.isEmpty() ? layerPackage : layerPackage + "." + subpackage;
  }
}
