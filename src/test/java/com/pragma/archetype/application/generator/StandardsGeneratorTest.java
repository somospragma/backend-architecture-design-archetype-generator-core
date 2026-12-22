package com.pragma.archetype.application.generator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.pragma.archetype.application.usecase.AddStandardUseCaseImpl;
import com.pragma.archetype.domain.model.config.ProjectConfig;
import com.pragma.archetype.domain.model.file.GeneratedFile;
import com.pragma.archetype.domain.model.project.ArchitectureType;
import com.pragma.archetype.domain.model.project.Framework;
import com.pragma.archetype.domain.model.project.Paradigm;
import com.pragma.archetype.infrastructure.adapter.out.config.YamlConfigurationAdapter;
import com.pragma.archetype.infrastructure.adapter.out.filesystem.LocalFileSystemAdapter;
import com.pragma.archetype.infrastructure.adapter.out.template.FreemarkerTemplateRepository;

/** Standards read from real files: the templates decide the content, the architecture the place. */
class StandardsGeneratorTest {

  private static final String BUILD = "buildscript {\n    dependencies {\n    }\n}\n\ndependencies {\n}\n";

  @TempDir
  Path templates;
  @TempDir
  Path project;

  private FreemarkerTemplateRepository repository;
  private StandardsGenerator generator;

  @BeforeEach
  void setUp() throws IOException {
    write(templates, "architectures/index.yml", """
        schemaVersion: 1
        architectures: [{name: single}, {name: multi}, {name: granular}]
        """);
    write(templates, "architectures/single/structure.yml", """
        architecture: single
        multiModule: false
        adapterPaths: {driven: "infrastructure/driven-adapters/{name}"}
        entityModule: domain
        moduleMetadata:
          - {name: domain, path: ".", packageTypes: {model: domain/model}}
        """);
    write(templates, "architectures/multi/structure.yml", """
        architecture: multi
        multiModule: true
        resourcesPath: infrastructure/src/main/resources
        entityModule: domain
        adapterPaths: {driven: "infrastructure/driven-adapters/{name}"}
        modules:
          - {name: domain, path: domain, packageTypes: {model: domain/model}}
          - {name: infrastructure, path: infrastructure}
        """);
    write(templates, "architectures/granular/structure.yml", """
        architecture: granular
        multiModule: true
        adaptersAsModules: true
        resourcesPath: application/app-service/src/main/resources
        entityModule: model
        adapterPaths: {driven: "infrastructure/driven-adapters/{name}"}
        modules:
          - {name: model, path: domain/model, packageTypes: {model: domain/model}}
          - {name: helpers, path: infrastructure/helpers}
          - {name: app-service, path: application/app-service}
        """);
    write(templates, "versions.yml", "schemaVersion: 1\nlibraries: {messages: \"9.1\"}\n");
    write(templates, "standards/index.yml", """
        standards:
          - {name: iso, description: Messages}
          - {name: other, description: Another}
        """);
    write(templates, "standards/iso/standard.yml", """
        files:
          - {source: domain/Iban.java.ftl, layer: domain, package: shared.iso}
          - {source: Mapper.java.ftl, layer: infrastructure}
          - {source: MapperTest.java.ftl, layer: test, package: iso}
        dependencies:
          - {layer: infrastructure, group: g, artifact: messages, versionRef: messages, excludeGroups: [old.xml]}
          - {layer: test, group: g, artifact: managed}
        """);
    write(templates, "standards/iso/domain/Iban.java.ftl", "package ${packageName};\n");
    write(templates, "standards/iso/Mapper.java.ftl", "package ${packageName};\nimport ${modelPackage}.shared.iso.Iban;\n");
    write(templates, "standards/iso/MapperTest.java.ftl", "package ${packageName};\nimport ${infrastructurePackage}.Mapper;\n");

    for (String type : List.of("AggregateRoot", "DomainEvent", "DomainException")) {
      write(templates, "common/domain/ddd/" + type + ".java.ftl", "package ${sharedPackage};\n");
    }

    repository = new FreemarkerTemplateRepository(templates);
    generator = new StandardsGenerator(repository, new LocalFileSystemAdapter());
  }

  @ParameterizedTest
  @CsvSource({
      "single,   '',             '',                      ''",
      "multi,    domain/,        infrastructure/,         infrastructure/",
      "granular, domain/model/,  infrastructure/helpers/, application/app-service/" })
  void placesEachLayerWhereTheArchitectureHasIt(String architecture, String domain, String infrastructure, String test) {
    List<GeneratedFile> files = generator.render(project, config(architecture), List.of("iso"), Map.of());

    assertThat(files).extracting(file -> project.relativize(file.path()).toString().replace('\\', '/')).containsExactly(
        domain + "src/main/java/co/pagos/domain/model/shared/iso/Iban.java",
        infrastructure + "src/main/java/co/pagos/infrastructure/standards/Mapper.java",
        test + "src/test/java/co/pagos/iso/MapperTest.java",
        domain + "src/main/java/co/pagos/domain/model/shared/AggregateRoot.java",
        domain + "src/main/java/co/pagos/domain/model/shared/DomainEvent.java",
        domain + "src/main/java/co/pagos/domain/model/shared/DomainException.java");
    assertThat(files.get(0).content()).contains("package co.pagos.domain.model.shared.iso;");
    assertThat(files.get(1).content()).contains("import co.pagos.domain.model.shared.iso.Iban;");
  }

  @Test
  void addsDependenciesToTheModuleOfTheirLayer() throws IOException {
    write(project, "infrastructure/helpers/build.gradle.kts", BUILD);
    write(project, "application/app-service/build.gradle.kts", BUILD);

    generator.addDependencies(project, config("granular"), List.of("iso"));
    generator.addDependencies(project, config("granular"), List.of("iso"));

    assertThat(Files.readString(project.resolve("infrastructure/helpers/build.gradle.kts")))
        .endsWith("\ndependencies {\n    implementation(\"g:messages:9.1\") {\n        exclude(group = \"old.xml\")\n    }\n}\n");
    assertThat(Files.readString(project.resolve("application/app-service/build.gradle.kts")))
        .endsWith("\ndependencies {\n    implementation(project(\":helpers\"))\n    testImplementation(\"g:managed\")\n}\n");
  }

  @Test
  void keepsTheSharedKernelTheProjectHas() throws IOException {
    write(project, "src/main/java/co/pagos/domain/model/shared/DomainException.java", "mine");

    List<GeneratedFile> files = generator.render(project, config("single"), List.of("iso"), Map.of());

    assertThat(files).extracting(file -> file.path().getFileName().toString())
        .contains("AggregateRoot.java").doesNotContain("DomainException.java");
  }

  @Test
  void rejectsUnknownStandardsListingTheValidOnes() {
    ProjectConfig config = config("single");
    List<String> names = List.of("iso", "bain");
    Map<String, Object> context = Map.of();
    assertThatThrownBy(() -> generator.render(project, config, names, context))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Unknown standard: bain. Valid values: iso, other");
  }

  @Test
  void saysWhenTheTemplatesProvideNoStandards() throws IOException {
    Files.delete(templates.resolve("standards/index.yml"));
    List<String> names = List.of("iso");
    assertThatThrownBy(() -> generator.requireAvailable(names))
        .hasMessageContaining("These templates provide no standards");
    assertThat(repository.listStandards()).isEmpty();
  }

  @Test
  void addsAStandardToAnExistingProjectOnlyOnce() throws IOException {
    write(project, "build.gradle.kts", BUILD);
    YamlConfigurationAdapter configuration = new YamlConfigurationAdapter();
    configuration.writeConfiguration(project, config("single"));
    var useCase = new AddStandardUseCaseImpl(
        new ProjectGenerator(repository, new LocalFileSystemAdapter()), configuration);

    assertThat(useCase.execute(project, "iso")).hasSize(6).allMatch(file -> Files.exists(file.path()));

    assertThat(configuration.readConfiguration(project).orElseThrow().activeStandards()).containsExactly("iso");
    assertThat(Files.readString(project.resolve("build.gradle.kts"))).contains("implementation(\"g:messages:9.1\")");
    assertThatThrownBy(() -> useCase.execute(project, "iso")).hasMessageContaining("already uses iso");
  }

  @Test
  void addingAStandardNeverOverwritesFilesNorDeclaresIt() throws IOException {
    write(project, "build.gradle.kts", BUILD);
    write(project, "src/main/java/co/pagos/infrastructure/standards/Mapper.java", "mine");
    YamlConfigurationAdapter configuration = new YamlConfigurationAdapter();
    configuration.writeConfiguration(project, config("single"));
    var useCase = new AddStandardUseCaseImpl(
        new ProjectGenerator(repository, new LocalFileSystemAdapter()), configuration);

    assertThatThrownBy(() -> useCase.execute(project, "iso")).hasMessageContaining("already exist").hasMessageContaining("Mapper.java");

    assertThat(Files.readString(project.resolve("src/main/java/co/pagos/infrastructure/standards/Mapper.java"))).isEqualTo("mine");
    assertThat(Files.readString(project.resolve("build.gradle.kts"))).isEqualTo(BUILD);
    assertThat(configuration.readConfiguration(project).orElseThrow().standards()).isEmpty();
  }

  @Test
  void addingAStandardNeedsAnInitializedProject() {
    var useCase = new AddStandardUseCaseImpl(
        new ProjectGenerator(repository, new LocalFileSystemAdapter()), new YamlConfigurationAdapter());
    assertThatThrownBy(() -> useCase.execute(project, "iso")).hasMessageContaining("not initialized");
  }

  @Test
  void initWithAnUnknownStandardWritesNothing() throws IOException {
    ProjectGenerator projectGenerator = new ProjectGenerator(repository, new LocalFileSystemAdapter());
    ProjectConfig config = config("single").withStandard("bain");

    assertThatThrownBy(() -> projectGenerator.generateProject(project, config)).hasMessageContaining("Unknown standard: bain");

    try (var files = Files.list(project)) {
      assertThat(files).isEmpty();
    }
  }

  private static ProjectConfig config(String architecture) {
    return ProjectConfig.builder().name("payments").basePackage("co.pagos")
        .architecture(ArchitectureType.fromValue(architecture)).paradigm(Paradigm.IMPERATIVE)
        .framework(Framework.SPRING).pluginVersion("1.3.0").build();
  }

  private static void write(Path root, String path, String content) throws IOException {
    Path file = root.resolve(path);
    Files.createDirectories(file.getParent());
    Files.writeString(file, content);
  }
}
