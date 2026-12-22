package com.pragma.archetype.domain.model.bian;

import java.util.List;

/** A service domain as the catalog index lists it, with the names of its aggregates. */
public record ServiceDomainSummary(String name, String title, String description, List<String> aggregates) {

  public ServiceDomainSummary {
    // It is also the name of a file in the templates
    if (name == null || !name.matches("[A-Za-z][A-Za-z0-9]*")) {
      throw new IllegalArgumentException("Invalid service domain name '" + name + "'");
    }
    title = title == null ? name : title;
    description = description == null ? "" : description;
    aggregates = List.copyOf(aggregates);
  }
}
