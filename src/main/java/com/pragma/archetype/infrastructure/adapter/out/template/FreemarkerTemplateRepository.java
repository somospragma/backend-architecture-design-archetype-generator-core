package com.pragma.archetype.infrastructure.adapter.out.template;

import java.io.IOException;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.pragma.archetype.domain.model.config.TemplateConfig;
import com.pragma.archetype.domain.model.template.TemplatesContract;
import com.pragma.archetype.domain.model.project.ArchitectureType;
import com.pragma.archetype.domain.model.bian.BianCatalog;
import com.pragma.archetype.domain.model.bian.ServiceDomain;
import com.pragma.archetype.domain.model.bian.ServiceDomainSummary;
import com.pragma.archetype.domain.model.standard.StandardDefinition;
import com.pragma.archetype.domain.model.standard.StandardSummary;
import com.pragma.archetype.domain.model.structure.StructureMetadata;
import com.pragma.archetype.domain.model.validation.ValidationResult;
import com.pragma.archetype.domain.port.out.HttpClientPort;
import com.pragma.archetype.domain.port.out.TemplateRepository;
import com.pragma.archetype.infrastructure.adapter.out.http.OkHttpClientAdapter;

import freemarker.core.TemplateClassResolver;
import freemarker.template.Configuration;
import freemarker.template.Template;
import freemarker.template.TemplateException;

/**
 * Adapter for template processing using Freemarker.
 * Supports loading templates from:
 * - Local filesystem (developer mode with localPath)
 * - Remote GitHub repository (production mode or developer mode with
 * repository)
 * - Embedded resources (fallback)
 */
public class FreemarkerTemplateRepository implements TemplateRepository, TemplateContentProvider {

  /**
   * Exception thrown when template processing fails.
   */
  public static class TemplateProcessingException extends RuntimeException {
    public TemplateProcessingException(String message, Throwable cause) {
      super(message, cause);
    }
  }

  private static final Logger logger = LoggerFactory.getLogger(FreemarkerTemplateRepository.class);

  private final Configuration freemarkerConfig;
  private final Path templatesBasePath;
  private final TemplateConfig templateConfig;
  private final GitHubTemplateDownloader downloader;
  private final StructureMetadataLoader structureMetadataLoader;
  private final TemplateVersionsLoader versionsLoader;
  private final ArchitectureIndexLoader architectureIndexLoader;
  private final StandardsLoader standardsLoader;
  private final BianCatalogLoader bianCatalogLoader = new BianCatalogLoader(this);
  private boolean compatibilityChecked;
  private AdapterMetadataLoader adapterMetadataLoader;
  private final TemplateSourceResolver sourceResolver;

  /**
   * Creates a repository with templates from local filesystem.
   *
   * @param templatesBasePath base path where templates are located
   */
  public FreemarkerTemplateRepository(Path templatesBasePath) {
    this.templatesBasePath = templatesBasePath;
    this.templateConfig = null;
    this.downloader = null;
    this.sourceResolver = null;
    this.freemarkerConfig = createFreemarkerConfiguration();
    this.structureMetadataLoader = new StructureMetadataLoader(this);
    this.versionsLoader = new TemplateVersionsLoader(this);
    this.architectureIndexLoader = new ArchitectureIndexLoader(this);
    this.standardsLoader = new StandardsLoader(this, versionsLoader);
  }

  /**
   * Creates a repository with template configuration.
   * Supports local path, remote repository, or embedded templates.
   * Uses TemplateSourceResolver to determine template source and configure
   * caching.
   *
   * @param templateConfig template configuration
   */
  public FreemarkerTemplateRepository(TemplateConfig templateConfig) {
    this.templateConfig = templateConfig;
    this.sourceResolver = new TemplateSourceResolver(templateConfig);

    // Resolve template source
    this.sourceResolver.resolveSource();
    this.sourceResolver.validateSource();

    // Log template source mode on initialization
    logger.info("Template source: {}", sourceResolver.getSourceDescription());

    // Configure based on resolved source
    if (sourceResolver.isLocalMode()) {
      // Local mode - use local path
      this.templatesBasePath = sourceResolver.getLocalPath();
      this.downloader = null;
      logger.info("Local mode active - caching disabled for hot reload");
    } else {
      // Remote mode - use downloader with caching
      this.templatesBasePath = null;
      HttpClientPort httpClient = new OkHttpClientAdapter();
      TemplateCache cache = new TemplateCache();
      this.downloader = new GitHubTemplateDownloader(httpClient, cache);
      logger.info("Remote mode active - caching enabled");
    }

    this.freemarkerConfig = createFreemarkerConfiguration();
    this.structureMetadataLoader = new StructureMetadataLoader(this);
    this.versionsLoader = new TemplateVersionsLoader(this);
    this.architectureIndexLoader = new ArchitectureIndexLoader(this);
    this.standardsLoader = new StandardsLoader(this, versionsLoader);
  }

  @Override
  public String processTemplate(String templatePath, Map<String, Object> context) {
    try {
      // Get template
      Template template = getTemplate(templatePath);

      // Process template with context
      StringWriter writer = new StringWriter();
      template.process(context, writer);

      return writer.toString();

    } catch (IOException e) {
      throw new TemplateProcessingException(
          "Failed to load template: " + templatePath,
          e);
    } catch (TemplateException e) {
      throw new TemplateProcessingException(
          "Failed to process template: " + templatePath,
          e);
    }
  }

  @Override
  public boolean templateExists(String templatePath) {
    // Check local filesystem first
    if (templatesBasePath != null) {
      Path fullPath = templatesBasePath.resolve(templatePath);
      if (Files.exists(fullPath)) {
        return true;
      }
    }

    // Check remote if configured
    if (downloader != null && templateConfig != null) {
      try {
        return downloader.templateExists(templateConfig, templatePath);
      } catch (Exception e) {
        // Continue to check embedded
      }
    }

    // Check embedded resources
    var resource = getClass().getClassLoader().getResourceAsStream("templates/" + templatePath);
    return resource != null;
  }

  @Override
  public String getTemplateContent(String templatePath) {
    // Try local filesystem first
    if (templatesBasePath != null) {
      try {
        Path fullPath = templatesBasePath.resolve(templatePath);
        if (Files.exists(fullPath)) {
          return Files.readString(fullPath);
        }
      } catch (IOException e) {
        // Continue to try other methods
      }
    }

    // Try remote download if configured
    if (downloader != null && templateConfig != null) {
      try {
        return downloader.downloadTemplate(templateConfig, templatePath);
      } catch (Exception e) {
        // Continue to try embedded
      }
    }

    // Try embedded resources as fallback
    try {
      var resource = getClass().getClassLoader().getResourceAsStream("templates/" + templatePath);
      if (resource != null) {
        return new String(resource.readAllBytes());
      }
    } catch (IOException e) {
      // Fall through to exception
    }

    throw new TemplateProcessingException(
        "Template not found: " + templatePath,
        null);
  }

  @Override
  public void copyBinaryFile(String templatePath, Path destination) {
    try {
      // Create parent directories if they don't exist
      Path parent = destination.getParent();
      if (parent != null && !Files.exists(parent)) {
        Files.createDirectories(parent);
      }

      // Try local filesystem first
      if (templatesBasePath != null) {
        Path sourcePath = templatesBasePath.resolve(templatePath);
        if (Files.exists(sourcePath)) {
          Files.copy(sourcePath, destination,
              java.nio.file.StandardCopyOption.REPLACE_EXISTING);
          return;
        }
      }

      // Try embedded resources as fallback
      var resource = getClass().getClassLoader().getResourceAsStream("templates/" + templatePath);
      if (resource != null) {
        Files.copy(resource, destination,
            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        return;
      }

      throw new TemplateProcessingException(
          "Binary file not found: " + templatePath,
          null);

    } catch (IOException e) {
      throw new TemplateProcessingException(
          "Failed to copy binary file: " + templatePath,
          e);
    }
  }

  /**
   * Gets the downloader instance (for testing or cache management).
   */
  public GitHubTemplateDownloader getDownloader() {
    return downloader;
  }

  @Override
  public StructureMetadata loadStructureMetadata(ArchitectureType architecture) {
    ensureCompatibleTemplates();
    return structureMetadataLoader.loadStructureMetadata(architecture);
  }

  @Override
  public com.pragma.archetype.domain.model.template.TemplateVersions loadVersions() {
    ensureCompatibleTemplates();
    return versionsLoader.load();
  }

  @Override
  public List<ArchitectureType> listArchitectures() {
    ensureCompatibleTemplates();
    return architectureIndexLoader.load();
  }

  @Override
  public List<StandardSummary> listStandards() {
    ensureCompatibleTemplates();
    return standardsLoader.list();
  }

  @Override
  public StandardDefinition loadStandard(String name) {
    ensureCompatibleTemplates();
    return standardsLoader.load(name);
  }

  @Override
  public BianCatalog loadBianCatalog() {
    ensureCompatibleTemplates();
    return bianCatalogLoader.load();
  }

  @Override
  public ServiceDomain loadServiceDomain(ServiceDomainSummary summary) {
    ensureCompatibleTemplates();
    return bianCatalogLoader.load(summary);
  }

  /**
   * Refuses templates whose schemaVersion this plugin does not understand,
   * before anything is generated from them. Templates that predate the index
   * have no schema and are accepted with a warning.
   */
  private void ensureCompatibleTemplates() {
    if (compatibilityChecked) {
      return;
    }
    var declared = architectureIndexLoader.schemaVersion();
    if (declared.isPresent()) {
      TemplatesContract.requireCompatible(declared.getAsInt(), describeSource());
    } else if (sourceResolver != null && !sourceResolver.isLocalMode()) {
      // Every published templates branch has an index, so a missing one means
      // the branch does not exist (e.g. no templates line yet for this major)
      throw new TemplateNotFoundException(String.format(
          "No %s found at %s. Check that the branch exists, or set templates.branch in .cleanarch.yml.",
          ArchitectureIndexLoader.INDEX_PATH, describeSource()));
    } else {
      logger.warn("Templates at {} declare no schemaVersion; assuming they are compatible", describeSource());
    }
    compatibilityChecked = true;
  }

  private String describeSource() {
    if (sourceResolver != null) {
      return sourceResolver.getSourceDescription();
    }
    return templatesBasePath != null ? templatesBasePath.toString() : "the configured template repository";
  }

  @Override
  public com.pragma.archetype.domain.model.adapter.AdapterMetadata loadAdapterMetadata(
      String adapterName,
      String framework,
      String paradigm,
      String adapterType) {
    if (adapterMetadataLoader == null) {
      adapterMetadataLoader = new AdapterMetadataLoader(this);
    }
    return adapterMetadataLoader.loadAdapterMetadata(adapterName, framework, paradigm, adapterType);
  }

  /**
   * Validates a template for FreeMarker syntax errors.
   * 
   * @param templatePath path to the template file
   * @return ValidationResult indicating if template is valid
   */
  @Override
  public ValidationResult validateTemplate(String templatePath) {
    try {
      // Check if template exists
      if (!templateExists(templatePath)) {
        return ValidationResult.failure("Template not found: " + templatePath);
      }

      // Get template content
      String content = getTemplateContent(templatePath);

      // Try to create a FreeMarker template to validate syntax
      new Template(templatePath, content, freemarkerConfig);

      // If we get here, syntax is valid
      return ValidationResult.success();

    } catch (freemarker.core.ParseException e) {
      return ValidationResult.failure(
          String.format("FreeMarker syntax error in '%s' at line %d: %s",
              templatePath, e.getLineNumber(), e.getMessage()));
    } catch (IOException e) {
      return ValidationResult.failure(
          String.format("Failed to load template '%s': %s", templatePath, e.getMessage()));
    } catch (Exception e) {
      return ValidationResult.failure(
          String.format("Template validation failed for '%s': %s", templatePath, e.getMessage()));
    }
  }

  /**
   * Extracts required variables from a template by parsing FreeMarker
   * expressions.
   * Identifies variables used in ${...} and #{...} expressions.
   * 
   * @param templatePath path to the template file
   * @return set of variable names used in the template
   */
  @Override
  public Set<String> extractRequiredVariables(String templatePath) {
    Set<String> variables = new HashSet<>();

    try {
      // Get template content
      String content = getTemplateContent(templatePath);

      // Pattern to match FreeMarker variable expressions: ${variable} or #{variable}
      // Also matches property access: ${object.property}
      Pattern variablePattern = Pattern.compile("\\$\\{([a-zA-Z_][a-zA-Z0-9_.]*)\\}|#\\{([a-zA-Z_][a-zA-Z0-9_.]*)\\}");
      Matcher matcher = variablePattern.matcher(content);

      while (matcher.find()) {
        // Get the variable name (either from group 1 or group 2)
        String variable = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);

        // Extract the root variable name (before any dots)
        String rootVariable = variable.split("\\.")[0];
        variables.add(rootVariable);
      }

      // Pattern to match FreeMarker directives with variables: <#if variable>, <#list
      // items as item>
      Pattern directivePattern = Pattern.compile("<#(?:if|elseif|list|assign)\\s+([a-zA-Z_][a-zA-Z0-9_]*)");
      matcher = directivePattern.matcher(content);

      while (matcher.find()) {
        variables.add(matcher.group(1));
      }

      logger.debug("Extracted {} variables from template '{}': {}",
          variables.size(), templatePath, variables);

    } catch (Exception e) {
      logger.warn("Failed to extract variables from template '{}': {}",
          templatePath, e.getMessage());
    }

    return variables;
  }

  /**
   * Validates a template against a set of required variables.
   * Checks if all variables used in the template are provided in the required
   * set.
   * 
   * @param templatePath      path to the template file
   * @param providedVariables set of variables that will be provided in the
   *                          context
   * @return ValidationResult indicating if all required variables are provided
   */
  public ValidationResult validateTemplateVariables(String templatePath, Set<String> providedVariables) {
    try {
      // First validate template syntax
      ValidationResult syntaxValidation = validateTemplate(templatePath);
      if (!syntaxValidation.valid()) {
        return syntaxValidation;
      }

      // Extract variables used in template
      Set<String> requiredVariables = extractRequiredVariables(templatePath);

      // Find undefined variables
      List<String> undefinedVariables = new ArrayList<>();
      for (String variable : requiredVariables) {
        if (!providedVariables.contains(variable)) {
          undefinedVariables.add(variable);
        }
      }

      if (!undefinedVariables.isEmpty()) {
        return ValidationResult.failure(
            String.format("Template '%s' uses undefined variables: %s. Available variables: %s",
                templatePath, undefinedVariables, providedVariables));
      }

      return ValidationResult.success();

    } catch (Exception e) {
      return ValidationResult.failure(
          String.format("Failed to validate template variables for '%s': %s",
              templatePath, e.getMessage()));
    }
  }

  @Override
  public String processInlineTemplate(String templateContent, Map<String, Object> context) {
    try {
      // Create a template from the string content
      Template template = new Template("inline", templateContent, freemarkerConfig);

      // Process template with context
      StringWriter writer = new StringWriter();
      template.process(context, writer);

      return writer.toString();

    } catch (IOException e) {
      throw new TemplateProcessingException(
          "Failed to create inline template",
          e);
    } catch (TemplateException e) {
      throw new TemplateProcessingException(
          "Failed to process inline template",
          e);
    }
  }

  @Override
  public List<String> listTemplatesInDirectory(String directoryPath) {
    List<String> templateFiles = new ArrayList<>();

    try {
      // Try local filesystem first
      if (templatesBasePath != null) {
        Path fullPath = templatesBasePath.resolve(directoryPath);
        if (Files.exists(fullPath) && Files.isDirectory(fullPath)) {
          try (var stream = Files.list(fullPath)) {
            stream.filter(Files::isRegularFile)
                .filter(path -> path.toString().endsWith(".ftl"))
                .forEach(path -> templateFiles.add(path.getFileName().toString()));
          }
          logger.debug("Found {} template files in local directory: {}", templateFiles.size(), directoryPath);
          return templateFiles;
        }
      }

      // Try remote if configured
      if (downloader != null && templateConfig != null) {
        // For remote mode, we would need to implement directory listing in
        // GitHubTemplateDownloader
        // For now, fall back to empty list
        logger.warn("Directory listing not yet supported for remote templates: {}", directoryPath);
      }

    } catch (IOException e) {
      logger.error("Failed to list templates in directory: {}", directoryPath, e);
    }

    return templateFiles;
  }

  /**
   * Gets a Freemarker template.
   */
  private Template getTemplate(String templatePath) throws IOException {
    // Get template content from appropriate source
    String content = getTemplateContent(templatePath);

    // Create template from string content
    return new Template(templatePath, content, freemarkerConfig);
  }

  /**
   * Creates and configures Freemarker.
   * Disables caching in local mode for hot reload.
   * Enables caching in remote mode for performance.
   */
  private Configuration createFreemarkerConfiguration() {
    Configuration config = new Configuration(Configuration.VERSION_2_3_32);

    try {
      // Set template directory if using local filesystem
      if (templatesBasePath != null && Files.exists(templatesBasePath)) {
        config.setDirectoryForTemplateLoading(templatesBasePath.toFile());
      }

      // Set default encoding
      config.setDefaultEncoding("UTF-8");

      // Templates may come from a remote repository: they must not be able to
      // instantiate Java classes (?new, e.g. freemarker.template.utility.Execute
      // runs OS commands) nor reach the Java API behind the data model (?api)
      config.setNewBuiltinClassResolver(TemplateClassResolver.ALLOWS_NOTHING_RESOLVER);
      config.setAPIBuiltinEnabled(false);

      // Set template exception handler
      config.setTemplateExceptionHandler(
          freemarker.template.TemplateExceptionHandler.RETHROW_HANDLER);

      // Don't log exceptions
      config.setLogTemplateExceptions(false);

      // Wrap unchecked exceptions
      config.setWrapUncheckedExceptions(true);

      // Configure caching based on mode
      if (sourceResolver != null && sourceResolver.isLocalMode()) {
        // Disable caching in local mode for hot reload
        config.setTemplateUpdateDelayMilliseconds(0);
        logger.debug("Template caching disabled for local mode hot reload");
      } else {
        // Enable caching in remote mode (default behavior)
        // Templates are cached indefinitely (5000ms is default, but we can increase it)
        config.setTemplateUpdateDelayMilliseconds(Integer.MAX_VALUE);
        logger.debug("Template caching enabled for remote mode");
      }

    } catch (IOException e) {
      throw new RuntimeException("Failed to configure Freemarker", e);
    }

    return config;
  }
}
