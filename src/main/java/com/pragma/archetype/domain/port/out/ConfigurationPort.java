package com.pragma.archetype.domain.port.out;

import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;

import com.pragma.archetype.domain.model.config.ProjectConfig;
import com.pragma.archetype.domain.model.config.TemplateConfig;

/**
 * Output port for reading and writing project configuration.
 * This port abstracts the configuration persistence mechanism.
 */
public interface ConfigurationPort {

  /**
   * Reads the project configuration from the specified directory.
   * 
   * @param projectPath the root directory of the project
   * @return Optional containing the configuration if it exists, empty otherwise
   */
  Optional<ProjectConfig> readConfiguration(Path projectPath);

  /**
   * Writes the project configuration to the specified directory.
   * Creates a .cleanarch.yml file in the project root.
   * 
   * @param projectPath the root directory of the project
   * @param config      the configuration to write
   */
  void writeConfiguration(Path projectPath, ProjectConfig config);

  /**
   * Checks if a configuration file exists in the project.
   * 
   * @param projectPath the root directory of the project
   * @return true if configuration exists, false otherwise
   */
  boolean configurationExists(Path projectPath);

  /**
   * Deletes the configuration file from the project.
   * 
   * @param projectPath the root directory of the project
   */
  void deleteConfiguration(Path projectPath);

  /**
   * Reads template configuration from .cleanarch.yml.
   * Parses the templates section including localPath, branch, mode, and cache
   * properties.
   * 
   * @param projectPath the root directory of the project
   * @return template configuration or default if not specified
   */
  TemplateConfig readTemplateConfiguration(Path projectPath);

  /**
   * Reads the standards section of .cleanarch.yml, which can be written before
   * the project is initialized.
   *
   * @param projectPath the root directory of the project
   * @return settings of each declared standard, empty if there are none
   */
  Map<String, Map<String, Object>> readStandards(Path projectPath);
}
