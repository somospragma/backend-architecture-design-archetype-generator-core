package com.pragma.archetype.infrastructure.adapter.in.gradle;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.options.Option;

import com.pragma.archetype.application.generator.EntityGenerator;
import com.pragma.archetype.domain.model.config.ProjectConfig;
import com.pragma.archetype.domain.model.ddd.BoundedContext;
import com.pragma.archetype.domain.model.ddd.DomainPackages;
import com.pragma.archetype.domain.model.entity.EntityField;
import com.pragma.archetype.domain.model.file.GeneratedFile;
import com.pragma.archetype.domain.model.structure.ModuleMetadata;
import com.pragma.archetype.domain.model.structure.StructureMetadata;
import com.pragma.archetype.domain.port.out.TemplateRepository;
import com.pragma.archetype.infrastructure.adapter.out.config.YamlConfigurationAdapter;
import com.pragma.archetype.infrastructure.adapter.out.filesystem.LocalFileSystemAdapter;

/**
 * Base of the tasks that add a DDD building block (value object, domain event)
 * to an aggregate or a bounded context declared in .cleanarch.yml.
 *
 * <p>
 * The target is {@code --aggregate}, or {@code --context} for a block shared
 * by the aggregates of a context. With neither, the only declared aggregate is
 * used; if there are several, the task fails listing them: Gradle tasks do not
 * ask questions.
 */
public abstract class DomainBuildingBlockTask extends DefaultTask {

  private static final String JAVA_TYPE_NAME = "[A-Z][A-Za-z0-9]*";
  private static final String JAVA_FIELD_NAME = "[a-z][A-Za-z0-9]*";

  private String blockName = "";
  private String fields = "";
  private String aggregate = "";
  private String context = "";

  @Option(option = "name", description = "Class name, PascalCase")
  public void setBlockName(String blockName) {
    this.blockName = blockName;
  }

  /** Class to generate (not getName(): that is the task's own name). */
  @Input
  public String getBlockName() {
    return blockName;
  }

  @Option(option = "fields", description = "Fields (format: name:Type,other:Type)")
  public void setFields(String fields) {
    this.fields = fields;
  }

  @Input
  @Optional
  public String getFields() {
    return fields;
  }

  @Option(option = "aggregate", description = "Aggregate it belongs to (declared in .cleanarch.yml)")
  public void setAggregate(String aggregate) {
    this.aggregate = aggregate;
  }

  @Input
  @Optional
  public String getAggregate() {
    return aggregate;
  }

  @Option(option = "context", description = "Bounded context it belongs to, when it is shared by several aggregates")
  public void setContext(String context) {
    this.context = context;
  }

  @Input
  @Optional
  public String getContext() {
    return context;
  }

  /** "value object" or "domain event", for messages. */
  protected abstract String kind();

  /** Whether {@code --fields} is required. */
  protected abstract boolean requiresFields();

  protected abstract List<GeneratedFile> generate(
      EntityGenerator generator,
      Path projectPath,
      ProjectConfig projectConfig,
      String modelPackage,
      String targetPackage,
      String aggregateName,
      List<EntityField> fieldList);

  @TaskAction
  public void run() {
    if (blockName == null || !blockName.matches(JAVA_TYPE_NAME)) {
      throw new GradleException("--name is required and must be PascalCase, for example --name=Money");
    }
    List<EntityField> fieldList = parseFields(fields);
    if (requiresFields() && fieldList.isEmpty()) {
      throw new GradleException("A " + kind() + " needs fields: --fields=amount:BigDecimal,currency:String");
    }

    Path projectPath = getProject().getProjectDir().toPath();
    ProjectConfig projectConfig = new YamlConfigurationAdapter().readConfiguration(projectPath)
        .orElseThrow(() -> new GradleException("Project is not initialized. Run 'initCleanArch' first."));

    TemplateRepository templateRepository = TemplateRepositoryFactory.create(projectPath, getLogger());
    String modelPackage = modelPackage(templateRepository, projectConfig);

    String aggregateName = "";
    String targetPackage;
    if (aggregate != null && !aggregate.isBlank()) {
      BoundedContext owner = projectConfig.contextOfAggregate(aggregate)
          .orElseThrow(() -> new GradleException("Aggregate " + aggregate + " is not declared. "
              + declaredAggregates(projectConfig)));
      aggregateName = aggregate;
      targetPackage = DomainPackages.aggregatePackage(modelPackage, owner.name(), aggregate);
    } else if (context != null && !context.isBlank()) {
      if (!DomainPackages.isValidContextName(context)) {
        throw new GradleException("Invalid bounded context '" + context
            + "': use one lowercase word (letters and digits), other than 'shared'");
      }
      targetPackage = DomainPackages.contextPackage(modelPackage, context);
    } else {
      List<String[]> all = new ArrayList<>();
      projectConfig.boundedContexts().forEach(c -> c.aggregates().forEach(a -> all.add(new String[] { c.name(), a.name() })));
      if (all.size() != 1) {
        throw new GradleException("Say where the " + kind() + " goes with --aggregate=<Aggregate> or --context=<context>. "
            + declaredAggregates(projectConfig));
      }
      aggregateName = all.get(0)[1];
      targetPackage = DomainPackages.aggregatePackage(modelPackage, all.get(0)[0], aggregateName);
    }

    EntityGenerator generator = new EntityGenerator(templateRepository, new LocalFileSystemAdapter());
    if (new LocalFileSystemAdapter().exists(generator.javaFile(projectPath, projectConfig, targetPackage, blockName))) {
      throw new GradleException(blockName + " already exists in " + targetPackage);
    }

    List<GeneratedFile> files = generate(generator, projectPath, projectConfig, modelPackage, targetPackage,
        aggregateName, fieldList);
    new LocalFileSystemAdapter().writeFiles(files);

    getLogger().lifecycle("✓ {} {} generated in {}", kind(), blockName, targetPackage);
    files.forEach(file -> getLogger().lifecycle("    - {}", file.path()));
  }

  private static String declaredAggregates(ProjectConfig projectConfig) {
    if (projectConfig.boundedContexts().isEmpty()) {
      return "No aggregates yet: create one with generateEntity.";
    }
    return "Declared aggregates: " + projectConfig.boundedContexts().stream()
        .flatMap(c -> c.aggregates().stream().map(a -> a.name() + " (" + c.name() + ")"))
        .collect(Collectors.joining(", "));
  }

  private static List<EntityField> parseFields(String text) {
    List<EntityField> result = new ArrayList<>();
    if (text == null || text.isBlank()) {
      return result;
    }
    for (String pair : text.split(",")) {
      String[] parts = pair.trim().split(":");
      if (parts.length != 2 || !parts[0].trim().matches(JAVA_FIELD_NAME) || parts[1].isBlank()) {
        throw new GradleException("Invalid field '" + pair.trim() + "'. Expected name:Type, for example amount:BigDecimal");
      }
      result.add(new EntityField(parts[0].trim(), parts[1].trim(), false));
    }
    return result;
  }

  /** Model package of the project, as structure.yml declares it. */
  private static String modelPackage(TemplateRepository templateRepository, ProjectConfig projectConfig) {
    try {
      StructureMetadata structure = templateRepository.loadStructureMetadata(projectConfig.architecture());
      ModuleMetadata entityModule = structure.getEntityModule();
      if (entityModule != null) {
        String suffix = entityModule.getPackage("model").replace("/", ".").replace("-", "");
        return suffix.isBlank() ? projectConfig.basePackage() : projectConfig.basePackage() + "." + suffix;
      }
    } catch (IllegalStateException | IllegalArgumentException e) {
      // Fall through to the default
    }
    return projectConfig.basePackage() + ".domain.model";
  }
}
