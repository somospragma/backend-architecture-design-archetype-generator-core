package com.pragma.archetype.infrastructure.adapter.in.gradle;

import java.util.List;
import java.util.stream.Stream;

/** Reads the options that take several values. */
final class CommaSeparated {

  private CommaSeparated() {
    // Utility class
  }

  /** The values without spaces around them, leaving out the blank ones. */
  static List<String> values(String option) {
    return Stream.of(option.split(",")).map(String::trim).filter(value -> !value.isEmpty()).toList();
  }
}
