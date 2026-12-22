package com.pragma.archetype.infrastructure.adapter.in.gradle;

import java.nio.file.Path;

import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.options.Option;

import com.pragma.archetype.domain.port.out.TemplateRepository.TemplateNotFoundException;

/**
 * Searches the BIAN service domains. Works before initCleanArch.
 *
 * <pre>
 * ./gradlew listServiceDomains --search=payment
 * </pre>
 */
public class ListServiceDomainsTask extends DefaultTask {

  private String search = "";

  @Option(option = "search", description = "Words to look for in the name, description and aggregates (English)")
  public void setSearch(String search) {
    this.search = search;
  }

  @Input
  public String getSearch() {
    return search;
  }

  @TaskAction
  public void listServiceDomains() {
    Path projectPath = getProject().getProjectDir().toPath();
    try {
      BianCatalogText.list(TemplateRepositoryFactory.create(projectPath, getLogger()).loadBianCatalog(), search)
          .forEach(line -> getLogger().lifecycle("{}", line));
    } catch (TemplateNotFoundException e) {
      throw new GradleException(e.getMessage(), e);
    }
  }
}
