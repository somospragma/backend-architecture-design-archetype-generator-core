package com.pragma.archetype.domain.model.ddd;

import java.util.List;
import java.util.Objects;

import com.pragma.archetype.domain.model.entity.EntityField;

/**
 * An aggregate declared in .cleanarch.yml: its root class name, the type of
 * its id and the fields of the root.
 *
 * @param name   root class name, PascalCase (Product)
 * @param idType String, Long or UUID
 * @param fields fields of the root, without the id
 */
public record AggregateDefinition(String name, String idType, List<EntityField> fields) {

  public AggregateDefinition {
    Objects.requireNonNull(name, "Aggregate name cannot be null");
    idType = idType == null || idType.isBlank() ? "String" : idType;
    fields = fields == null ? List.of() : List.copyOf(fields);
  }
}
