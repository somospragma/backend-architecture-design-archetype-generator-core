package com.pragma.archetype.application.generator;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.pragma.archetype.domain.model.config.ProjectConfig;
import com.pragma.archetype.domain.model.file.GeneratedFile;
import com.pragma.archetype.domain.model.standard.StandardDefinition;
import com.pragma.archetype.domain.model.standard.StandardDependency;
import com.pragma.archetype.domain.model.standard.StandardFile;
import com.pragma.archetype.domain.model.standard.StandardLayer;
import com.pragma.archetype.domain.model.standard.StandardSummary;
import com.pragma.archetype.domain.model.structure.ModuleMetadata;
import com.pragma.archetype.domain.model.structure.StructureMetadata;
import com.pragma.archetype.domain.port.out.FileSystemPort;
import com.pragma.archetype.domain.port.out.TemplateRepository;
import com.pragma.archetype.domain.service.BuildFileMerger;

/**
 * Adds optional standards (such as ISO 20022 or BIAN) to a project. The
 * templates say what each standard contains; this class places it in the
 * modules and packages of the project's architecture.
 */
public class StandardsGenerator {

  /** Module adapters share when each adapter is its own module. */
  private static final String SHARED_INFRASTRUCTURE_MODULE = "helpers";

  private final TemplateRepository templateRepository;
  private final FileSystemPort fileSystemPort;
  private final EntityGenerator entityGenerator;
  private final BuildFileMerger buildFileMerger = new BuildFileMerger();

  public StandardsGenerator(TemplateRepository templateRepository, FileSystemPort fileSystemPort) {
    this.templateRepository = templateRepository;
    this.fileSystemPort = fileSystemPort;
    this.entityGenerator = new EntityGenerator(templateRepository, fileSystemPort);
  }

  /**
   * Fails, listing the valid ones, if the templates do not provide a standard.
   */
  public void requireAvailable(Collection<String> names) {
    if (names.isEmpty()) {
      return;
    }
    List<String> available = templateRepository.listStandards().stream().map(StandardSummary::name).toList();
    List<String> unknown = names.stream().filter(name -> !available.contains(name)).toList();
    if (!unknown.isEmpty()) {
      throw new IllegalArgumentException("Unknown standard: " + String.join(", ", unknown) + ". "
          + (available.isEmpty()
              ? "These templates provide no standards."
              : "Valid values: " + String.join(", ", available)));
    }
  }

  /**
   * Renders the files of the standards, without writing them, plus the shared
   * kernel of the domain if a standard adds to the domain and it is missing.
   *
   * @param context template variables of the project
   * @throws IllegalStateException if a file already exists
   */
  public List<GeneratedFile> render(
      Path projectPath, ProjectConfig config, Collection<String> names, Map<String, Object> context) {
    requireAvailable(names);
    List<GeneratedFile> files = new ArrayList<>();
    if (names.isEmpty()) {
      return files;
    }

    StructureMetadata structure = templateRepository.loadStructureMetadata(config.architecture());
    for (String name : names) {
      StandardDefinition definition = templateRepository.loadStandard(name);
      for (StandardFile file : definition.files()) {
        String javaPackage = file.packageUnder(layerPackage(structure, config, file.layer()));
        Map<String, Object> fileContext = new HashMap<>(context);
        fileContext.put("packageName", javaPackage);
        fileContext.put("modelPackage", layerPackage(structure, config, StandardLayer.DOMAIN));
        fileContext.put("infrastructurePackage", layerPackage(structure, config, StandardLayer.INFRASTRUCTURE));

        Path target = projectPath
            .resolve(modulePath(structure, file.layer()))
            .resolve(file.layer() == StandardLayer.TEST ? structure.getTestDirectory() : structure.getSourceDirectory())
            .resolve(javaPackage.replace('.', '/'))
            .resolve(file.fileName())
            .normalize();
        files.add(GeneratedFile.javaSource(target,
            templateRepository.processTemplate(definition.templatePath(file), fileContext)));
      }
    }

    String existing = files.stream().map(GeneratedFile::path).filter(fileSystemPort::exists)
        .map(path -> projectPath.relativize(path).toString()).collect(Collectors.joining(", "));
    if (!existing.isEmpty()) {
      throw new IllegalStateException("These files already exist: " + existing);
    }
    if (names.stream().anyMatch(this::addsToTheDomain)) {
      files.addAll(entityGenerator.sharedKernel(
          projectPath, config, layerPackage(structure, config, StandardLayer.DOMAIN)));
    }
    return files;
  }

  private boolean addsToTheDomain(String standard) {
    return templateRepository.loadStandard(standard).files().stream()
        .anyMatch(file -> file.layer() == StandardLayer.DOMAIN);
  }

  /**
   * Adds the libraries of the standards to the build files of their modules.
   * When the infrastructure of the standards is a module of its own, the
   * application module depends on it.
   */
  public void addDependencies(Path projectPath, ProjectConfig config, Collection<String> names) {
    if (names.isEmpty()) {
      return;
    }
    StructureMetadata structure = templateRepository.loadStructureMetadata(config.architecture());
    Map<Path, String> updated = new LinkedHashMap<>();
    for (String name : names) {
      for (StandardDependency dependency : templateRepository.loadStandard(name).dependencies()) {
        Path buildFile = projectPath.resolve(modulePath(structure, dependency.layer()))
            .resolve("build.gradle.kts").normalize();
        String content = updated.computeIfAbsent(buildFile, fileSystemPort::readFile);
        updated.put(buildFile, buildFileMerger.addDependency(content,
            dependency.layer() == StandardLayer.TEST ? "testImplementation" : "implementation",
            dependency.coordinate(), dependency.excludedGroups()));
      }
    }
    String infrastructureModule = modulePath(structure, StandardLayer.INFRASTRUCTURE);
    if (!infrastructureModule.equals(structure.applicationModulePath())) {
      Path buildFile = projectPath.resolve(structure.applicationModulePath()).resolve("build.gradle.kts").normalize();
      updated.put(buildFile, buildFileMerger.addProjectDependency(
          updated.computeIfAbsent(buildFile, fileSystemPort::readFile), ":" + SHARED_INFRASTRUCTURE_MODULE));
    }
    updated.forEach((path, content) -> fileSystemPort.writeFile(GeneratedFile.create(path, content)));
  }

  private static String layerPackage(StructureMetadata structure, ProjectConfig config, StandardLayer layer) {
    return switch (layer) {
      case DOMAIN -> structure.packageForType(config.basePackage(), "model");
      case INFRASTRUCTURE -> config.basePackage() + ".infrastructure.standards";
      case TEST -> config.basePackage();
    };
  }

  private static String modulePath(StructureMetadata structure, StandardLayer layer) {
    return switch (layer) {
      case DOMAIN -> structure.modulePathForPackageType("model");
      case INFRASTRUCTURE -> structure.getModuleMetadata().stream()
          .filter(module -> structure.generatesMultiModuleProject())
          .filter(module -> SHARED_INFRASTRUCTURE_MODULE.equals(module.getName()))
          .map(ModuleMetadata::getPath)
          .findFirst()
          .orElseGet(structure::applicationModulePath);
      case TEST -> structure.applicationModulePath();
    };
  }
}
