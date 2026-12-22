package com.pragma.archetype.domain.model.bian;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** A service domain the project implements, with some of its aggregates. */
public record SelectedServiceDomain(String name, List<SelectedAggregate> aggregates) {

  public SelectedServiceDomain {
    aggregates = List.copyOf(aggregates);
  }

  /** Bounded context of the service domain: its name as a package. */
  public String context() {
    return name.toLowerCase(Locale.ROOT);
  }

  /** This service domain with the aggregates and operations of both. */
  SelectedServiceDomain merge(SelectedServiceDomain other) {
    Map<String, SelectedAggregate> merged = new LinkedHashMap<>();
    aggregates.forEach(aggregate -> merged.put(aggregate.name(), aggregate));
    other.aggregates().forEach(aggregate -> merged.merge(aggregate.name(), aggregate, SelectedAggregate::merge));
    return new SelectedServiceDomain(name, List.copyOf(merged.values()));
  }
}
