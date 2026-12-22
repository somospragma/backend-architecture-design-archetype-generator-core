package com.pragma.archetype.domain.model.standard;

/** A standard the templates provide, as listed in {@code standards/index.yml}. */
public record StandardSummary(String name, String description) {

  public StandardSummary {
    if (name == null || !name.matches("[a-z][a-z0-9-]*")) {
      throw new IllegalArgumentException("Invalid standard name '" + name + "': use lowercase letters, digits and hyphens");
    }
    description = description == null ? "" : description;
  }
}
