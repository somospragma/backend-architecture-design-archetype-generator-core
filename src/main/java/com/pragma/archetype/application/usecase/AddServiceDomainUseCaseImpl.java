package com.pragma.archetype.application.usecase;

import java.nio.file.Path;
import java.util.List;

import com.pragma.archetype.domain.model.bian.BianSelection;
import com.pragma.archetype.domain.model.config.ProjectConfig;
import com.pragma.archetype.domain.port.in.AddServiceDomainUseCase;
import com.pragma.archetype.domain.port.out.ConfigurationPort;
import com.pragma.archetype.domain.service.ServiceDomainSelector;

/** Checks the choice against the catalog and declares it in .cleanarch.yml. */
public class AddServiceDomainUseCaseImpl implements AddServiceDomainUseCase {

  private final ServiceDomainSelector selector;
  private final ConfigurationPort configurationPort;

  public AddServiceDomainUseCaseImpl(ServiceDomainSelector selector, ConfigurationPort configurationPort) {
    this.selector = selector;
    this.configurationPort = configurationPort;
  }

  @Override
  public BianSelection execute(Path projectPath, String name, List<String> aggregates, List<String> operations) {
    ProjectConfig config = configurationPort.readConfiguration(projectPath)
        .orElseThrow(() -> new IllegalStateException("Project is not initialized. Run 'initCleanArch' first."));
    ProjectConfig updated = selector.declare(config, name, aggregates, operations);
    configurationPort.writeConfiguration(projectPath, updated);
    return updated.bian().orElseThrow();
  }
}
