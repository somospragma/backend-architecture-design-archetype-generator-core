package com.pragma.archetype.application.generator;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

import com.pragma.archetype.domain.model.structure.StructureMetadata;
import com.pragma.archetype.domain.model.usecase.UseCaseConfig;

/**
 * Finds the aggregates, value objects and entities a project already has in
 * its domain model, so generated code can name and import them.
 */
public final class DomainTypeResolver {

  private static final String JAVA_EXTENSION = ".java";

  /** Packages that declare each simple name. */
  private final Map<String, TreeSet<String>> packages = new TreeMap<>();

  public DomainTypeResolver(Path projectPath, StructureMetadata structureMetadata) {
    Path sources = projectPath
        .resolve(structureMetadata.modulePathForPackageType("model"))
        .resolve(structureMetadata.getSourceDirectory());
    String modelPackage = structureMetadata.packageForType("", "model");
    if (modelPackage == null || !Files.isDirectory(sources)) {
      return;
    }
    try (Stream<Path> files = Files.walk(sources)) {
      files.filter(file -> file.toString().endsWith(JAVA_EXTENSION)).forEach(file -> {
        String packageName = sources.relativize(file.getParent()).toString().replace(file.getFileSystem().getSeparator(), ".");
        if (("." + packageName + ".").contains(modelPackage + ".")) {
          String simpleName = file.getFileName().toString().replace(JAVA_EXTENSION, "");
          packages.computeIfAbsent(simpleName, name -> new TreeSet<>()).add(packageName);
        }
      });
    } catch (IOException e) {
      throw new UncheckedIOException("Could not read the domain model in " + sources, e);
    }
  }

  /** Reference to a domain type; {@code Object} when the project does not have it yet. */
  JavaTypes.Reference reference(String name) {
    TreeSet<String> found = packages.get(name);
    if (found == null) {
      return new JavaTypes.Reference("Object", null);
    }
    if (found.size() > 1) {
      throw new IllegalArgumentException("Type " + name + " exists in several packages: "
          + String.join(", ", found) + ". Write it with its package, for example "
          + found.first() + "." + name);
    }
    return new JavaTypes.Reference(name, found.first() + "." + name);
  }

  /** Types the methods use that the project does not have; they are generated as {@code Object}. */
  public List<String> missingTypes(List<UseCaseConfig.UseCaseMethod> methods) {
    return methods.stream()
        .flatMap(method -> Stream.concat(Stream.of(method.returnType()),
            method.parameters().stream().map(UseCaseConfig.MethodParameter::type)))
        .flatMap(type -> JavaTypes.names(JavaTypes.parse(type)).stream())
        .filter(name -> !JavaTypes.isJdkType(name) && !name.contains(".") && !packages.containsKey(name))
        .filter(name -> !ReactiveTypes.isReactive(name))
        .distinct()
        .sorted()
        .toList();
  }
}
