package com.pragma.archetype.infrastructure.config;

import org.gradle.api.Plugin;
import org.gradle.api.Project;

import com.pragma.archetype.infrastructure.adapter.in.gradle.AddServiceDomainTask;
import com.pragma.archetype.infrastructure.adapter.in.gradle.AddStandardTask;
import com.pragma.archetype.infrastructure.adapter.in.gradle.ClearTemplateCacheTask;
import com.pragma.archetype.infrastructure.adapter.in.gradle.GenerateDomainEventTask;
import com.pragma.archetype.infrastructure.adapter.in.gradle.GenerateEntityTask;
import com.pragma.archetype.infrastructure.adapter.in.gradle.GenerateValueObjectTask;
import com.pragma.archetype.infrastructure.adapter.in.gradle.GenerateInputAdapterTask;
import com.pragma.archetype.infrastructure.adapter.in.gradle.GenerateOutputAdapterTask;
import com.pragma.archetype.infrastructure.adapter.in.gradle.GenerateUseCaseTask;
import com.pragma.archetype.infrastructure.adapter.in.gradle.InitCleanArchTask;
import com.pragma.archetype.infrastructure.adapter.in.gradle.ListComponentsTask;
import com.pragma.archetype.infrastructure.adapter.in.gradle.ListServiceDomainsTask;
import com.pragma.archetype.infrastructure.adapter.in.gradle.ListStandardsTask;
import com.pragma.archetype.infrastructure.adapter.in.gradle.ShowServiceDomainTask;
import com.pragma.archetype.infrastructure.adapter.in.gradle.UpdateTemplatesTask;
import com.pragma.archetype.infrastructure.adapter.in.gradle.ValidateStructureTask;
import com.pragma.archetype.infrastructure.adapter.in.gradle.ValidateTemplatesTask;

/**
 * Gradle plugin for Clean Architecture Generator.
 * Registers tasks and configures the plugin.
 */
public class CleanArchPlugin implements Plugin<Project> {

  @Override
  public void apply(Project project) {
    // Register initCleanArch task
    project.getTasks().register("initCleanArch", InitCleanArchTask.class, task -> {
      task.setGroup("clean architecture");
      task.setDescription("Initialize a clean architecture project");
    });

    project.getTasks().register("listStandards", ListStandardsTask.class, task -> {
      task.setGroup("clean architecture");
      task.setDescription("List the optional standards the templates provide");
    });

    project.getTasks().register("addStandard", AddStandardTask.class, task -> {
      task.setGroup("clean architecture");
      task.setDescription("Add an optional standard to an existing project");
    });

    project.getTasks().register("listServiceDomains", ListServiceDomainsTask.class, task -> {
      task.setGroup("clean architecture");
      task.setDescription("Search the BIAN service domains");
    });

    project.getTasks().register("showServiceDomain", ShowServiceDomainTask.class, task -> {
      task.setGroup("clean architecture");
      task.setDescription("Show the aggregates and operations of a BIAN service domain");
    });

    project.getTasks().register("addServiceDomain", AddServiceDomainTask.class, task -> {
      task.setGroup("clean architecture");
      task.setDescription("Add a BIAN service domain, or more of one, to an existing project");
    });

    // Register generateEntity task
    project.getTasks().register("generateEntity", GenerateEntityTask.class, task -> {
      task.setGroup("clean architecture");
      task.setDescription("Generate an aggregate root and its creation event");
    });

    project.getTasks().register("generateValueObject", GenerateValueObjectTask.class, task -> {
      task.setGroup("clean architecture");
      task.setDescription("Generate a value object of an aggregate or a bounded context");
    });

    project.getTasks().register("generateDomainEvent", GenerateDomainEventTask.class, task -> {
      task.setGroup("clean architecture");
      task.setDescription("Generate a domain event of an aggregate or a bounded context");
    });

    // Register generateUseCase task
    project.getTasks().register("generateUseCase", GenerateUseCaseTask.class, task -> {
      task.setGroup("clean architecture");
      task.setDescription("Generate a use case (port and implementation)");
    });

    // Register generateOutputAdapter task
    project.getTasks().register("generateOutputAdapter", GenerateOutputAdapterTask.class, task -> {
      task.setGroup("clean architecture");
      task.setDescription("Generate an output adapter (Redis, MongoDB, etc.)");
    });

    // Register generateInputAdapter task
    project.getTasks().register("generateInputAdapter", GenerateInputAdapterTask.class, task -> {
      task.setGroup("clean architecture");
      task.setDescription("Generate an input adapter (REST controller, GraphQL resolver, etc.)");
    });

    // Register updateTemplates task
    project.getTasks().register("updateTemplates", UpdateTemplatesTask.class, task -> {
      task.setGroup("clean architecture");
      task.setDescription("Update templates by clearing cache and forcing re-download");
    });

    // Register clearTemplateCache task
    project.getTasks().register("clearTemplateCache", ClearTemplateCacheTask.class, task -> {
      task.setGroup("clean architecture");
      task.setDescription("Clear the local template cache");
    });

    // Register validateTemplates task
    project.getTasks().register("validateTemplates", ValidateTemplatesTask.class, task -> {
      task.setGroup("clean architecture");
      task.setDescription("Validate architecture and adapter templates");
    });

    // Register validateStructure task
    project.getTasks().register("validateStructure", ValidateStructureTask.class, task -> {
      task.setGroup("clean architecture");
      task.setDescription("Validate project architecture by copying ArchUnit tests from templates and running them");
    });

    // Register listComponents task
    project.getTasks().register("listComponents", ListComponentsTask.class, task -> {
      task.setGroup("clean architecture");
      task.setDescription("List all generated components (adapters, entities, use cases)");
    });
  }
}
