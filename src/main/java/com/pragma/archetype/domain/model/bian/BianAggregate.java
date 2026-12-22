package com.pragma.archetype.domain.model.bian;

import java.util.List;

/**
 * An aggregate of a service domain.
 *
 * @param name         Java class name
 * @param officialName name in BIAN, which may not be valid in Java
 * @param type         control record or behavior qualifier
 * @param operations   operations the specification publishes
 */
public record BianAggregate(String name, String officialName, Type type, List<BianOperation> operations) {

  /** What the aggregate is in BIAN. */
  public enum Type {
    /** Control record: the main aggregate of the service domain. */
    CR,
    /** Behavior qualifier: an additional aggregate. */
    BQ
  }

  public BianAggregate {
    if (name == null || type == null) {
      throw new IllegalArgumentException("Each aggregate needs 'name' and 'type'");
    }
    officialName = officialName == null ? name : officialName;
    operations = List.copyOf(operations);
  }
}
