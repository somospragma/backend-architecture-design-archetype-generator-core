package com.pragma.archetype.infrastructure.adapter.in.gradle;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.options.Option;

import com.pragma.archetype.application.generator.EntityGenerator;
import com.pragma.archetype.application.usecase.GenerateEntityUseCaseImpl;
import com.pragma.archetype.domain.model.config.ProjectConfig;
import com.pragma.archetype.domain.model.ddd.BoundedContext;
import com.pragma.archetype.domain.model.ddd.DomainPackages;
import com.pragma.archetype.domain.model.entity.EntityConfig;
import com.pragma.archetype.domain.model.entity.EntityField;
import com.pragma.archetype.domain.model.validation.ValidationResult;
import com.pragma.archetype.domain.port.in.GenerateEntityUseCase;
import com.pragma.archetype.domain.port.in.GenerateEntityUseCase.GenerationResult;
import com.pragma.archetype.domain.port.out.ConfigurationPort;
import com.pragma.archetype.domain.port.out.FileSystemPort;
import com.pragma.archetype.domain.port.out.TemplateRepository;
import com.pragma.archetype.domain.service.ConfigurationValidator;
import com.pragma.archetype.domain.service.EntityValidator;
import com.pragma.archetype.infrastructure.adapter.out.config.YamlConfigurationAdapter;
import com.pragma.archetype.infrastructure.adapter.out.filesystem.LocalFileSystemAdapter;

/**
 * Gradle task for generating domain entities.
 * 
 * Usage:
 * ./gradlew generateEntity --name=User
 * --fields=name:String,email:String,age:Integer
 */
public class GenerateEntityTask extends DefaultTask {

  private String entityName = "";
  private String fields = "";
  private String packageName = "";
  private String context = "";
  private boolean hasId = true;
  private String idType = "String";

  @Option(option = "name", description = "Entity name (e.g., User, Product)")
  public void setEntityName(String entityName) {
    this.entityName = entityName;
  }

  @Input
  public String getEntityName() {
    return entityName;
  }

  @Option(option = "fields", description = "Entity fields (format: name:type,email:String,age:Integer)")
  public void setFields(String fields) {
    this.fields = fields;
  }

  @Input
  public String getFields() {
    return fields;
  }

  @Option(option = "context", description = "Bounded context of the aggregate (default: from the project name, e.g. payments-service -> payments)")
  public void setContext(String context) {
    this.context = context;
  }

  @Input
  @Optional
  public String getContext() {
    return context;
  }

  @Option(option = "packageName", description = "Package name (optional, auto-detected from .cleanarch.yml)")
  public void setPackageName(String packageName) {
    this.packageName = packageName;
  }

  @Input
  @Optional
  public String getPackageName() {
    return packageName;
  }

  @Option(option = "hasId", description = "Deprecated: an aggregate root always has an id")
  public void setHasId(boolean hasId) {
    this.hasId = hasId;
  }

  @Input
  public boolean getHasId() {
    return hasId;
  }

  @Option(option = "idType", description = "ID field type: String, Long, UUID (default: String)")
  public void setIdType(String idType) {
    this.idType = idType;
  }

  @Input
  public String getIdType() {
    return idType;
  }

  @TaskAction
  public void generateEntity() {
    getLogger().lifecycle("Generating aggregate: {}", entityName);

    try {
      // 1. Validate project configuration exists
      Path projectPath = getProject().getProjectDir().toPath();
      FileSystemPort fileSystemPort = new LocalFileSystemAdapter();
      ConfigurationPort configurationPort = new YamlConfigurationAdapter();

      ConfigurationValidator configValidator = new ConfigurationValidator(fileSystemPort, configurationPort);
      ValidationResult configValidation = configValidator.validateProjectConfig(projectPath);

      if (configValidation.isInvalid()) {
        getLogger().error("✗ Configuration validation failed:");
        configValidation.errors().forEach(error -> getLogger().error("  {}", error));
        throw new RuntimeException("Configuration validation failed. Please fix the errors above.");
      }

      // 2. Validate inputs
      validateInputs();

      // 3. Resolve package name (auto-detect if not provided)
      String resolvedPackageName = resolvePackageName();

      // 4. Parse fields
      List<EntityField> entityFields = parseFields(fields);

      // 5. An aggregate always has an id: drop an 'id' field to avoid duplication
      if (!hasId) {
        getLogger().warn("--hasId=false is ignored: an aggregate root always has an id");
      }
      {
        entityFields = entityFields.stream()
            .filter(field -> !field.name().equalsIgnoreCase("id"))
            .toList();
      }

      // 6. Create configuration
      EntityConfig config = EntityConfig.builder()
          .name(entityName)
          .fields(entityFields)
          .hasId(hasId)
          .idType(idType)
          .packageName(resolvedPackageName)
          .context(resolveContext())
          .build();

      // 7. Setup dependencies (reuse instances from validation)
      TemplateRepository templateRepository = createTemplateRepository();

      // 8. Setup use case
      EntityValidator validator = new EntityValidator(fileSystemPort);
      EntityGenerator generator = new EntityGenerator(templateRepository, fileSystemPort);
      GenerateEntityUseCase useCase = new GenerateEntityUseCaseImpl(
          validator,
          generator,
          configurationPort,
          fileSystemPort);

      // 9. Execute use case
      GenerationResult result = useCase.execute(projectPath, config);

      // 10. Handle result
      if (result.success()) {
        getLogger().lifecycle("✓ Entity generated successfully!");
        getLogger().lifecycle("  Generated {} file(s)", result.generatedFiles().size());
        result.generatedFiles().forEach(file -> getLogger().lifecycle("    - {}", file.path()));
      } else {
        getLogger().error("✗ Failed to generate entity:");
        result.errors().forEach(error -> getLogger().error("  - {}", error));
        throw new RuntimeException("Entity generation failed");
      }

    } catch (Exception e) {
      getLogger().error("✗ Error generating entity: {}", e.getMessage());
      throw new RuntimeException("Entity generation failed", e);
    }
  }

  /** The given context, or the default one derived from the project name. */
  private String resolveContext() {
    if (context != null && !context.isBlank()) {
      return context.trim();
    }
    Path projectPath = getProject().getProjectDir().toPath();
    return new YamlConfigurationAdapter().readConfiguration(projectPath)
        .map(config -> config.contextOfAggregate(entityName)
            .map(BoundedContext::name)
            .orElseGet(() -> config.boundedContexts().size() == 1
                ? config.boundedContexts().get(0).name()
                : DomainPackages.defaultContext(config.name())))
        .orElse("core");
  }

  /**
   * Validates task inputs.
   */
  private void validateInputs() {
    if (entityName.isBlank()) {
      throw new IllegalArgumentException(
          "Entity name is required. Use --name=User");
    }

    if (fields.isBlank()) {
      throw new IllegalArgumentException(
          "Entity fields are required. Use --fields=name:String,email:String");
    }
  }

  /**
   * Resolves package name from .cleanarch.yml if not provided.
   */
  private String resolvePackageName() {
    // If packageName is provided, use it
    if (packageName != null && !packageName.isBlank()) {
      return packageName;
    }

    // Otherwise, read from .cleanarch.yml and structure.yml
    try {
      ConfigurationPort configurationPort = new YamlConfigurationAdapter();
      Path projectPath = getProject().getProjectDir().toPath();
      ProjectConfig projectConfig = configurationPort.readConfiguration(projectPath)
          .orElseThrow(() -> new IllegalArgumentException(".cleanarch.yml not found"));

      // Load StructureMetadata to get module-aware package resolution
      TemplateRepository templateRepository = createTemplateRepository();
      com.pragma.archetype.domain.model.structure.StructureMetadata structureMetadata = templateRepository
          .loadStructureMetadata(projectConfig.architecture());

      // Use the entityModule's packageTypes to resolve the model package
      try {
        com.pragma.archetype.domain.model.structure.ModuleMetadata entityModule = structureMetadata.getEntityModule();
        if (entityModule != null) {
          String modelPackage = entityModule.getPackage("model");
          // Convert filesystem path to package notation: "domain/model" → "domain.model", "model" → "model"
          String packageSuffix = modelPackage.replace("/", ".").replace("-", "");
          if (packageSuffix.isBlank()) {
            return projectConfig.basePackage();
          }
          return projectConfig.basePackage() + "." + packageSuffix;
        }
      } catch (IllegalStateException | IllegalArgumentException e) {
        // Fall through to default
      }

      // Fallback: entities go in domain.model
      return projectConfig.basePackage() + ".domain.model";
    } catch (Exception e) {
      throw new IllegalArgumentException(
          "Could not auto-detect package name. Please provide --packageName or ensure .cleanarch.yml exists", e);
    }
  }

  /**
   * Parses field string into EntityField list.
   * Format: "name:String,email:String,age:Integer"
   */
  private List<EntityField> parseFields(String fieldsStr) {
    List<EntityField> result = new ArrayList<>();

    String[] fieldPairs = fieldsStr.split(",");
    for (String pair : fieldPairs) {
      String[] parts = pair.trim().split(":");
      if (parts.length != 2) {
        throw new IllegalArgumentException(
            "Invalid field format: " + pair + ". Expected format: name:type");
      }

      String fieldName = parts[0].trim();
      String fieldType = parts[1].trim();
      boolean nullable = false;

      // Check for nullable marker (e.g., "name:String?")
      if (fieldType.endsWith("?")) {
        nullable = true;
        fieldType = fieldType.substring(0, fieldType.length() - 1);
      }

      result.add(new EntityField(fieldName, fieldType, nullable));
    }

    return result;
  }

  /**
   * Creates template repository.
   */
  private TemplateRepository createTemplateRepository() {
    Path projectDir = getProject().getProjectDir().toPath();
    return TemplateRepositoryFactory.create(projectDir, getLogger());
  }
}
