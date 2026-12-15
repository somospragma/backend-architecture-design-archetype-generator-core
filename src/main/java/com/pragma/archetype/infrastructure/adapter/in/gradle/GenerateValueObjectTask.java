package com.pragma.archetype.infrastructure.adapter.in.gradle;

import java.nio.file.Path;
import java.util.List;

import com.pragma.archetype.application.generator.EntityGenerator;
import com.pragma.archetype.domain.model.config.ProjectConfig;
import com.pragma.archetype.domain.model.entity.EntityField;
import com.pragma.archetype.domain.model.file.GeneratedFile;

/**
 * Generates a value object: an immutable record, valid from its constructor.
 *
 * <pre>
 * ./gradlew generateValueObject --name=Money --fields=amount:BigDecimal,currency:String --aggregate=Payment
 * </pre>
 */
public class GenerateValueObjectTask extends DomainBuildingBlockTask {

  @Override
  protected String kind() {
    return "value object";
  }

  @Override
  protected boolean requiresFields() {
    return true;
  }

  @Override
  protected List<GeneratedFile> generate(EntityGenerator generator, Path projectPath, ProjectConfig projectConfig,
      String modelPackage, String targetPackage, String aggregateName, List<EntityField> fields) {
    return generator.generateValueObject(projectPath, projectConfig, modelPackage, targetPackage, getBlockName(), fields);
  }
}
