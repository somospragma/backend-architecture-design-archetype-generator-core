package com.pragma.archetype.infrastructure.adapter.in.gradle;

import java.nio.file.Path;

import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.options.Option;

import com.pragma.archetype.application.usecase.AddServiceDomainUseCaseImpl;
import com.pragma.archetype.domain.model.bian.BianSelection;
import com.pragma.archetype.domain.port.out.TemplateRepository.TemplateNotFoundException;
import com.pragma.archetype.domain.service.ServiceDomainSelector;
import com.pragma.archetype.infrastructure.adapter.out.config.YamlConfigurationAdapter;

/**
 * Adds a BIAN service domain to an existing project, or more aggregates and
 * operations of one it already has.
 *
 * <pre>
 * ./gradlew addServiceDomain --name=PaymentOrderInitiation --aggregates=Compliance
 * </pre>
 */
public class AddServiceDomainTask extends DefaultTask {

  private String serviceDomain = "";
  private String aggregates = "";
  private String operations = "";

  @Option(option = "name", description = "Service domain to add (see listServiceDomains)")
  public void setServiceDomain(String serviceDomain) {
    this.serviceDomain = serviceDomain;
  }

  /** Service domain to add (not getName(): that is the task's own name). */
  @Input
  public String getServiceDomain() {
    return serviceDomain;
  }

  @Option(option = "aggregates", description = "Aggregates to implement, comma separated (default: the control record)")
  public void setAggregates(String aggregates) {
    this.aggregates = aggregates;
  }

  @Input
  public String getAggregates() {
    return aggregates;
  }

  @Option(option = "operations", description = "Operations to implement, comma separated: Aggregate.Operation (default: all of each aggregate)")
  public void setOperations(String operations) {
    this.operations = operations;
  }

  @Input
  public String getOperations() {
    return operations;
  }

  @TaskAction
  public void addServiceDomain() {
    if (serviceDomain.isBlank()) {
      throw new GradleException("--name is required. Run listServiceDomains to see the valid values.");
    }
    Path projectPath = getProject().getProjectDir().toPath();
    try {
      ServiceDomainSelector selector = new ServiceDomainSelector(
          TemplateRepositoryFactory.create(projectPath, getLogger()));
      BianSelection selection = new AddServiceDomainUseCaseImpl(selector, new YamlConfigurationAdapter())
          .execute(projectPath, serviceDomain, CommaSeparated.values(aggregates), CommaSeparated.values(operations));
      getLogger().lifecycle("✓ .cleanarch.yml updated");
      BianCatalogText.selection(selection).forEach(line -> getLogger().lifecycle("{}", line));
    } catch (TemplateNotFoundException | IllegalArgumentException | IllegalStateException e) {
      throw new GradleException(e.getMessage(), e);
    }
  }
}
