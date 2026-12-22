package com.pragma.archetype.domain.port.in;

import java.nio.file.Path;
import java.util.List;

import com.pragma.archetype.domain.model.bian.BianSelection;

/** Adds a BIAN service domain, or more of one, to an existing project. */
public interface AddServiceDomainUseCase {

  /**
   * @param name       service domain
   * @param aggregates aggregates to add; by default, its control record
   * @param operations operations to add, as {@code Aggregate.Operation}; by
   *                   default, all of each aggregate
   * @return everything the project implements of BIAN
   * @throws IllegalArgumentException if something is not in the catalog
   * @throws IllegalStateException    if the project is not initialized
   */
  BianSelection execute(Path projectPath, String name, List<String> aggregates, List<String> operations);
}
