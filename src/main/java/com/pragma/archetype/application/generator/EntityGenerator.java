package com.pragma.archetype.application.generator;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.pragma.archetype.domain.model.config.ProjectConfig;
import com.pragma.archetype.domain.model.ddd.DomainPackages;
import com.pragma.archetype.domain.model.entity.EntityConfig;
import com.pragma.archetype.domain.model.entity.EntityField;
import com.pragma.archetype.domain.model.error.StructureErrorMessages;
import com.pragma.archetype.domain.model.file.GeneratedFile;
import com.pragma.archetype.domain.model.structure.ModuleMetadata;
import com.pragma.archetype.domain.model.structure.StructureMetadata;
import com.pragma.archetype.domain.port.out.FileSystemPort;
import com.pragma.archetype.domain.port.out.TemplateRepository;

/**
 * Generates DDD building blocks in the domain model:
 *
 * <ul>
 * <li>an aggregate root with its creation event, in
 * {@code <model>.<context>.<aggregate>};</li>
 * <li>value objects and domain events of an aggregate or a context;</li>
 * <li>the shared kernel ({@code AggregateRoot}, {@code DomainEvent},
 * {@code DomainException}) in {@code <model>.shared}, the first time it is
 * needed.</li>
 * </ul>
 */
public class EntityGenerator {

  private static final String TEMPLATES = "common/domain/ddd/";
  private static final Set<String> PRIMITIVES = Set.of(
      "byte", "short", "int", "long", "float", "double", "boolean", "char");

  private final TemplateRepository templateRepository;
  private final FileSystemPort fileSystemPort;

  public EntityGenerator(TemplateRepository templateRepository, FileSystemPort fileSystemPort) {
    this.templateRepository = templateRepository;
    this.fileSystemPort = fileSystemPort;
  }

  /**
   * Generates the aggregate root of {@code entityConfig} and its creation
   * event. {@code entityConfig.packageName()} is the model package and
   * {@code entityConfig.context()} the bounded context.
   */
  public List<GeneratedFile> generateEntity(
      Path projectPath,
      ProjectConfig projectConfig,
      EntityConfig entityConfig) {

    String modelPackage = entityConfig.packageName();
    String aggregatePackage = DomainPackages.aggregatePackage(
        modelPackage, entityConfig.context(), entityConfig.name());

    Map<String, Object> context = baseContext(modelPackage, aggregatePackage, entityConfig.fields());
    context.put("entityName", entityConfig.name());
    context.put("idType", entityConfig.idType());
    boolean generatesId = !"Long".equals(entityConfig.idType());
    context.put("generatesId", generatesId);
    context.put("newIdExpression", "UUID".equals(entityConfig.idType())
        ? "UUID.randomUUID()"
        : "UUID.randomUUID().toString()");
    context.put("needsUUID", (boolean) context.get("needsUUID") || "UUID".equals(entityConfig.idType()));

    List<GeneratedFile> files = new ArrayList<>(sharedKernel(projectPath, projectConfig, modelPackage));
    files.add(render(projectPath, projectConfig, aggregatePackage, entityConfig.name(), "Aggregate.java.ftl", context));
    files.add(render(projectPath, projectConfig, aggregatePackage, entityConfig.name() + "Created",
        "CreatedEvent.java.ftl", context));
    return files;
  }

  /**
   * Generates a value object (a record) in {@code targetPackage}: the package
   * of an aggregate or of a context.
   */
  public List<GeneratedFile> generateValueObject(
      Path projectPath,
      ProjectConfig projectConfig,
      String modelPackage,
      String targetPackage,
      String name,
      List<EntityField> fields) {

    Map<String, Object> context = baseContext(modelPackage, targetPackage, fields);
    context.put("valueObjectName", name);

    List<GeneratedFile> files = new ArrayList<>(sharedKernel(projectPath, projectConfig, modelPackage));
    files.add(render(projectPath, projectConfig, targetPackage, name, "ValueObject.java.ftl", context));
    return files;
  }

  /**
   * Generates a domain event (a record implementing DomainEvent) in
   * {@code targetPackage}.
   *
   * @param aggregateName aggregate that raises it, for the Javadoc; may be empty
   */
  public List<GeneratedFile> generateDomainEvent(
      Path projectPath,
      ProjectConfig projectConfig,
      String modelPackage,
      String targetPackage,
      String name,
      String aggregateName,
      List<EntityField> fields) {

    Map<String, Object> context = baseContext(modelPackage, targetPackage, fields);
    context.put("eventName", name);
    context.put("aggregateName", aggregateName == null ? "" : aggregateName);

    List<GeneratedFile> files = new ArrayList<>(sharedKernel(projectPath, projectConfig, modelPackage));
    files.add(render(projectPath, projectConfig, targetPackage, name, "DomainEventRecord.java.ftl", context));
    return files;
  }

  /** Path of the Java file of {@code className} in {@code javaPackage}. */
  public Path javaFile(Path projectPath, ProjectConfig projectConfig, String javaPackage, String className) {
    return sourceRoot(projectPath, projectConfig)
        .resolve(javaPackage.replace('.', '/'))
        .resolve(className + ".java");
  }

  /** Shared kernel files that do not exist yet. */
  private List<GeneratedFile> sharedKernel(Path projectPath, ProjectConfig projectConfig, String modelPackage) {
    String sharedPackage = DomainPackages.sharedPackage(modelPackage);
    Map<String, Object> context = new HashMap<>();
    context.put("sharedPackage", sharedPackage);

    List<GeneratedFile> files = new ArrayList<>();
    for (String type : List.of("AggregateRoot", "DomainEvent", "DomainException")) {
      if (!fileSystemPort.exists(javaFile(projectPath, projectConfig, sharedPackage, type))) {
        files.add(render(projectPath, projectConfig, sharedPackage, type, type + ".java.ftl", context));
      }
    }
    return files;
  }

  private GeneratedFile render(
      Path projectPath,
      ProjectConfig projectConfig,
      String javaPackage,
      String className,
      String template,
      Map<String, Object> context) {

    Path file = javaFile(projectPath, projectConfig, javaPackage, className);
    String content = templateRepository.processTemplate(TEMPLATES + template, context);
    fileSystemPort.createDirectory(file.getParent());
    return GeneratedFile.javaSource(file, content);
  }

  private Map<String, Object> baseContext(String modelPackage, String javaPackage, List<EntityField> fields) {
    Map<String, Object> context = new HashMap<>();
    context.put("packageName", javaPackage);
    context.put("sharedPackage", DomainPackages.sharedPackage(modelPackage));
    context.put("fields", fieldMaps(fields));
    context.put("needsUUID", hasType(fields, "UUID"));
    context.put("needsLocalDateTime", hasType(fields, "LocalDateTime"));
    context.put("needsBigDecimal", hasType(fields, "BigDecimal"));
    context.put("needsLocalDate", hasType(fields, "LocalDate"));
    return context;
  }

  /** Fields as maps for FreeMarker, with whether the type is primitive. */
  public static List<Map<String, Object>> fieldMaps(List<EntityField> fields) {
    List<Map<String, Object>> maps = new ArrayList<>();
    for (EntityField field : fields) {
      Map<String, Object> map = new HashMap<>();
      map.put("name", field.name());
      map.put("type", field.type());
      map.put("primitive", PRIMITIVES.contains(field.type()));
      maps.add(map);
    }
    return maps;
  }

  private static boolean hasType(List<EntityField> fields, String type) {
    return fields.stream().anyMatch(f -> f.type().equals(type));
  }

  /** Source root of the module that holds the domain model. */
  private Path sourceRoot(Path projectPath, ProjectConfig projectConfig) {
    StructureMetadata structureMetadata = templateRepository.loadStructureMetadata(projectConfig.architecture());

    if (!structureMetadata.generatesMultiModuleProject()) {
      return projectPath.resolve(structureMetadata.getSourceDirectory());
    }

    try {
      ModuleMetadata entityModule = structureMetadata.getEntityModule();
      return projectPath.resolve(entityModule.getPath()).resolve(structureMetadata.getSourceDirectory());
    } catch (IllegalStateException e) {
      throw new IllegalStateException(
          StructureErrorMessages.ENTITY_MODULE_NOT_CONFIGURED + ": " + e.getMessage(), e);
    }
  }
}
