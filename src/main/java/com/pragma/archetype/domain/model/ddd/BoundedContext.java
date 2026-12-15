package com.pragma.archetype.domain.model.ddd;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A bounded context of the service and the aggregates it holds.
 *
 * @param name       package name of the context, lowercase (catalog)
 * @param aggregates aggregates of the context
 */
public record BoundedContext(String name, List<AggregateDefinition> aggregates) {

  public BoundedContext {
    Objects.requireNonNull(name, "Bounded context name cannot be null");
    aggregates = aggregates == null ? List.of() : List.copyOf(aggregates);
  }

  public Optional<AggregateDefinition> findAggregate(String aggregateName) {
    return aggregates.stream().filter(a -> a.name().equals(aggregateName)).findFirst();
  }

  /** This context with the aggregate added, or replaced if one has its name. */
  public BoundedContext withAggregate(AggregateDefinition aggregate) {
    List<AggregateDefinition> updated = new ArrayList<>(aggregates);
    updated.removeIf(a -> a.name().equals(aggregate.name()));
    updated.add(aggregate);
    return new BoundedContext(name, updated);
  }
}
