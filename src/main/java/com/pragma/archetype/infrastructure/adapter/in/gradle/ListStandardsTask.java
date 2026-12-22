package com.pragma.archetype.infrastructure.adapter.in.gradle;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;

import com.pragma.archetype.domain.model.config.ProjectConfig;
import com.pragma.archetype.domain.model.standard.StandardSummary;
import com.pragma.archetype.infrastructure.adapter.out.config.YamlConfigurationAdapter;

/**
 * Lists the optional standards the templates provide and marks the ones the
 * project uses. Works before initCleanArch.
 *
 * <pre>
 * ./gradlew listStandards
 * </pre>
 */
public class ListStandardsTask extends DefaultTask {

  @TaskAction
  public void listStandards() {
    Path projectPath = getProject().getProjectDir().toPath();
    List<StandardSummary> standards = TemplateRepositoryFactory.create(projectPath, getLogger()).listStandards();
    if (standards.isEmpty()) {
      getLogger().lifecycle("These templates provide no optional standards.");
      return;
    }

    Set<String> active = new YamlConfigurationAdapter().readConfiguration(projectPath)
        .map(ProjectConfig::activeStandards).orElse(Set.of());
    getLogger().lifecycle("Optional standards:");
    standards.forEach(standard -> getLogger().lifecycle("  {} {} - {}",
        active.contains(standard.name()) ? "✓" : "•", standard.name(), standard.description()));
    getLogger().lifecycle("");
    getLogger().lifecycle("New project:      initCleanArch --standards=<name>[,<name>]");
    getLogger().lifecycle("Existing project: addStandard --name=<name>");
    getLogger().lifecycle("BIAN:             initCleanArch --serviceDomain=<name> (see listServiceDomains)");
  }
}
