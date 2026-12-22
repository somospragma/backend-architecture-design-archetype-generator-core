package com.pragma.archetype.domain.port.in;

import java.nio.file.Path;
import java.util.List;

import com.pragma.archetype.domain.model.file.GeneratedFile;

/** Adds an optional standard to a project that already exists. */
public interface AddStandardUseCase {

  /**
   * @param projectPath root directory of the project
   * @param standard    name of the standard, as the templates list it
   * @return the files added
   * @throws IllegalStateException    if the project is not initialized, already
   *                                  uses the standard, or has files in its place
   * @throws IllegalArgumentException if the templates do not provide it
   */
  List<GeneratedFile> execute(Path projectPath, String standard);
}
