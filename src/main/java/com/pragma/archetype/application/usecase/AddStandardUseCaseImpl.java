package com.pragma.archetype.application.usecase;

import java.nio.file.Path;
import java.util.List;

import com.pragma.archetype.application.generator.ProjectGenerator;
import com.pragma.archetype.domain.model.bian.BianSelection;
import com.pragma.archetype.domain.model.config.ProjectConfig;
import com.pragma.archetype.domain.model.file.GeneratedFile;
import com.pragma.archetype.domain.port.in.AddStandardUseCase;
import com.pragma.archetype.domain.port.out.ConfigurationPort;

/** Generates the standard first and declares it in .cleanarch.yml last. */
public class AddStandardUseCaseImpl implements AddStandardUseCase {

  private final ProjectGenerator projectGenerator;
  private final ConfigurationPort configurationPort;

  public AddStandardUseCaseImpl(ProjectGenerator projectGenerator, ConfigurationPort configurationPort) {
    this.projectGenerator = projectGenerator;
    this.configurationPort = configurationPort;
  }

  @Override
  public List<GeneratedFile> execute(Path projectPath, String standard) {
    ProjectConfig config = configurationPort.readConfiguration(projectPath)
        .orElseThrow(() -> new IllegalStateException("Project is not initialized. Run 'initCleanArch' first."));
    if (BianSelection.STANDARD.equals(standard)) {
      throw new IllegalArgumentException("BIAN needs a service domain: use addServiceDomain --name=<name>");
    }
    if (config.activeStandards().contains(standard)) {
      throw new IllegalStateException("The project already uses " + standard + " (see standards in .cleanarch.yml)");
    }

    ProjectConfig updated = config.withStandard(standard);
    List<GeneratedFile> files = projectGenerator.addStandards(projectPath, updated, List.of(standard));
    configurationPort.writeConfiguration(projectPath, updated);
    return files;
  }
}
