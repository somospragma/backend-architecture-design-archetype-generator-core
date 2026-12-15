package com.pragma.archetype.infrastructure.adapter.in.gradle;

import java.nio.file.Path;
import java.util.List;

import com.pragma.archetype.application.generator.EntityGenerator;
import com.pragma.archetype.domain.model.config.ProjectConfig;
import com.pragma.archetype.domain.model.entity.EntityField;
import com.pragma.archetype.domain.model.file.GeneratedFile;

/**
 * Generates a domain event: an immutable record implementing DomainEvent, with
 * its occurredOn instant.
 *
 * <pre>
 * ./gradlew generateDomainEvent --name=PaymentExecuted --fields=paymentId:String --aggregate=Payment
 * </pre>
 */
public class GenerateDomainEventTask extends DomainBuildingBlockTask {

  @Override
  protected String kind() {
    return "domain event";
  }

  @Override
  protected boolean requiresFields() {
    return false;
  }

  @Override
  protected List<GeneratedFile> generate(EntityGenerator generator, Path projectPath, ProjectConfig projectConfig,
      String modelPackage, String targetPackage, String aggregateName, List<EntityField> fields) {
    return generator.generateDomainEvent(projectPath, projectConfig, modelPackage, targetPackage, getBlockName(),
        aggregateName, fields);
  }
}
