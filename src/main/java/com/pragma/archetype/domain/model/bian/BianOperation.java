package com.pragma.archetype.domain.model.bian;

import java.util.List;

/**
 * An operation of an aggregate, with its official route.
 *
 * @param name          action term, such as {@code Initiate}
 * @param method        HTTP method
 * @param path          official path, with its variables in braces
 * @param summary       what it does, empty if the specification does not say
 * @param iso20022Types ISO 20022 types its messages use
 */
public record BianOperation(String name, String method, String path, String summary, List<String> iso20022Types) {

  public BianOperation {
    if (name == null || method == null || path == null) {
      throw new IllegalArgumentException("Each operation needs 'name', 'method' and 'path'");
    }
    summary = summary == null ? "" : summary;
    iso20022Types = List.copyOf(iso20022Types);
  }
}
