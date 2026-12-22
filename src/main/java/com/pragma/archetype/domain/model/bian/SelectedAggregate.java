package com.pragma.archetype.domain.model.bian;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** An aggregate the project implements, with the operations it takes care of. */
public record SelectedAggregate(String name, List<String> operations) {

  public SelectedAggregate {
    operations = List.copyOf(operations);
  }

  /** This aggregate with the operations of both. */
  SelectedAggregate merge(SelectedAggregate other) {
    Set<String> merged = new LinkedHashSet<>(operations);
    merged.addAll(other.operations());
    return new SelectedAggregate(name, new ArrayList<>(merged));
  }
}
