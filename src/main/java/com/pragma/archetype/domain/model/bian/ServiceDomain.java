package com.pragma.archetype.domain.model.bian;

import java.util.List;

/** A BIAN service domain with its aggregates, the control record first. */
public record ServiceDomain(String name, String title, String description, List<BianAggregate> aggregates) {

  public ServiceDomain {
    if (name == null) {
      throw new IllegalArgumentException("A service domain needs 'name'");
    }
    title = title == null ? name : title;
    description = description == null ? "" : description;
    aggregates = List.copyOf(aggregates);
  }
}
