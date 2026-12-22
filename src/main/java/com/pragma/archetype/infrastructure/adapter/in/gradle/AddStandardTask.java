package com.pragma.archetype.infrastructure.adapter.in.gradle;

import java.nio.file.Path;
import java.util.List;

import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.options.Option;

import com.pragma.archetype.application.generator.ProjectGenerator;
import com.pragma.archetype.application.usecase.AddStandardUseCaseImpl;
import com.pragma.archetype.domain.model.file.GeneratedFile;
import com.pragma.archetype.infrastructure.adapter.out.config.YamlConfigurationAdapter;
import com.pragma.archetype.infrastructure.adapter.out.filesystem.LocalFileSystemAdapter;

/**
 * Adds an optional standard to an existing project.
 *
 * <pre>
 * ./gradlew addStandard --name=iso20022
 * </pre>
 */
public class AddStandardTask extends DefaultTask {

  private String standardName = "";

  @Option(option = "name", description = "Standard to add (see listStandards)")
  public void setStandardName(String standardName) {
    this.standardName = standardName;
  }

  /** Standard to add (not getName(): that is the task's own name). */
  @Input
  public String getStandardName() {
    return standardName;
  }

  @TaskAction
  public void addStandard() {
    if (standardName == null || standardName.isBlank()) {
      throw new GradleException("--name is required. Run listStandards to see the valid values.");
    }
    Path projectPath = getProject().getProjectDir().toPath();
    ProjectGenerator generator = new ProjectGenerator(
        TemplateRepositoryFactory.create(projectPath, getLogger()), new LocalFileSystemAdapter());
    try {
      List<GeneratedFile> files = new AddStandardUseCaseImpl(generator, new YamlConfigurationAdapter())
          .execute(projectPath, standardName.trim());
      getLogger().lifecycle("✓ {} added to the project", standardName.trim());
      files.forEach(file -> getLogger().lifecycle("    - {}", projectPath.relativize(file.path())));
    } catch (IllegalArgumentException | IllegalStateException e) {
      throw new GradleException(e.getMessage(), e);
    }
  }
}
