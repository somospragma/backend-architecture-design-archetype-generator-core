package com.pragma.archetype.domain.model.standard;

import java.util.List;

/** What a standard adds to a project, as declared by its {@code standard.yml}. */
public record StandardDefinition(String name, List<StandardFile> files, List<StandardDependency> dependencies) {

  public StandardDefinition {
    files = files == null ? List.of() : List.copyOf(files);
    dependencies = dependencies == null ? List.of() : List.copyOf(dependencies);
  }

  /** Template path of a file inside the templates repository. */
  public String templatePath(StandardFile file) {
    return "standards/" + name + "/" + file.source();
  }
}
