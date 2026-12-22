package com.pragma.archetype.infrastructure.adapter.in.gradle;

import java.nio.file.Path;
import java.util.List;

import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.options.Option;

import com.pragma.archetype.domain.model.bian.BianCatalog;
import com.pragma.archetype.domain.model.bian.ServiceDomainSummary;
import com.pragma.archetype.domain.port.out.TemplateRepository;
import com.pragma.archetype.domain.port.out.TemplateRepository.TemplateNotFoundException;

/**
 * Shows the aggregates, operations and routes of a BIAN service domain. Works
 * before initCleanArch.
 *
 * <pre>
 * ./gradlew showServiceDomain --name=PaymentOrderInitiation
 * </pre>
 */
public class ShowServiceDomainTask extends DefaultTask {

  private String serviceDomain = "";

  @Option(option = "name", description = "Service domain to show (see listServiceDomains)")
  public void setServiceDomain(String serviceDomain) {
    this.serviceDomain = serviceDomain;
  }

  /** Service domain to show (not getName(): that is the task's own name). */
  @Input
  public String getServiceDomain() {
    return serviceDomain;
  }

  @TaskAction
  public void showServiceDomain() {
    if (serviceDomain.isBlank()) {
      throw new GradleException("--name is required. Run listServiceDomains to see the valid values.");
    }
    Path projectPath = getProject().getProjectDir().toPath();
    try {
      TemplateRepository templates = TemplateRepositoryFactory.create(projectPath, getLogger());
      BianCatalog catalog = templates.loadBianCatalog();
      ServiceDomainSummary summary = catalog.find(serviceDomain)
          .orElseThrow(() -> new GradleException(notFound(catalog)));
      BianCatalogText.show(catalog.version(), templates.loadServiceDomain(summary))
          .forEach(line -> getLogger().lifecycle("{}", line));
    } catch (TemplateNotFoundException e) {
      throw new GradleException(e.getMessage(), e);
    }
  }

  private String notFound(BianCatalog catalog) {
    List<String> suggestions = catalog.suggestions(serviceDomain);
    return "BIAN " + catalog.version() + " has no service domain '" + serviceDomain.trim() + "'. "
        + (suggestions.isEmpty()
            ? "Search with: listServiceDomains --search=<words>"
            : "Did you mean " + String.join(", ", suggestions) + "?");
  }
}
