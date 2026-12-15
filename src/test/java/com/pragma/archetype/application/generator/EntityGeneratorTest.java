package com.pragma.archetype.application.generator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pragma.archetype.domain.model.config.ProjectConfig;
import com.pragma.archetype.domain.model.entity.EntityConfig;
import com.pragma.archetype.domain.model.entity.EntityField;
import com.pragma.archetype.domain.model.file.GeneratedFile;
import com.pragma.archetype.domain.model.project.ArchitectureType;
import com.pragma.archetype.domain.model.project.Framework;
import com.pragma.archetype.domain.model.project.Paradigm;
import com.pragma.archetype.domain.model.structure.ModuleMetadata;
import com.pragma.archetype.domain.model.structure.StructureMetadata;
import com.pragma.archetype.domain.port.out.FileSystemPort;
import com.pragma.archetype.domain.port.out.TemplateRepository;
import com.pragma.archetype.test.StructureMetadataTestHelper;

@ExtendWith(MockitoExtension.class)
class EntityGeneratorTest {

  private static final String SRC = "src/main/java/";

  @Mock
  private TemplateRepository templateRepository;

  @Mock
  private FileSystemPort fileSystemPort;

  private EntityGenerator generator;

  @BeforeEach
  void setUp() {
    generator = new EntityGenerator(templateRepository, fileSystemPort);
  }

  private static ProjectConfig project(ArchitectureType architecture) {
    return ProjectConfig.builder()
        .name("test-project")
        .basePackage("com.test")
        .architecture(architecture)
        .paradigm(Paradigm.REACTIVE)
        .framework(Framework.SPRING)
        .pluginVersion("1.0.0")
        .build();
  }

  private static EntityConfig product(String idType, List<EntityField> fields) {
    return EntityConfig.builder()
        .name("Product")
        .packageName("com.test.domain.model")
        .context("catalog")
        .idType(idType)
        .fields(fields)
        .build();
  }

  private void singleModule() {
    StructureMetadata metadata = StructureMetadataTestHelper.createMinimal(
        "hexagonal-single",
        Map.of("driven", "infrastructure/driven-adapters/{name}",
            "driving", "infrastructure/entry-points/{name}"));
    when(templateRepository.loadStructureMetadata(any())).thenReturn(metadata);
    when(templateRepository.processTemplate(anyString(), anyMap())).thenReturn("class X {}");
  }

  private static List<String> paths(List<GeneratedFile> files) {
    return files.stream().map(f -> f.path().toString().replace('\\', '/')).toList();
  }

  @Test
  void generatesAggregateRootCreationEventAndSharedKernel() {
    singleModule();

    List<GeneratedFile> files = generator.generateEntity(Path.of("/p"), project(ArchitectureType.HEXAGONAL_SINGLE),
        product("String", List.of(new EntityField("name", "String", false))));

    assertThat(paths(files)).containsExactly(
        "/p/" + SRC + "com/test/domain/model/shared/AggregateRoot.java",
        "/p/" + SRC + "com/test/domain/model/shared/DomainEvent.java",
        "/p/" + SRC + "com/test/domain/model/shared/DomainException.java",
        "/p/" + SRC + "com/test/domain/model/catalog/product/Product.java",
        "/p/" + SRC + "com/test/domain/model/catalog/product/ProductCreated.java");
    verify(templateRepository).processTemplate(eq("common/domain/ddd/Aggregate.java.ftl"), anyMap());
    verify(templateRepository).processTemplate(eq("common/domain/ddd/CreatedEvent.java.ftl"), anyMap());
  }

  @Test
  void doesNotRegenerateAnExistingSharedKernel() {
    singleModule();
    when(fileSystemPort.exists(any())).thenReturn(true);

    List<GeneratedFile> files = generator.generateEntity(Path.of("/p"), project(ArchitectureType.HEXAGONAL_SINGLE),
        product("String", List.of()));

    assertThat(paths(files)).containsExactly(
        "/p/" + SRC + "com/test/domain/model/catalog/product/Product.java",
        "/p/" + SRC + "com/test/domain/model/catalog/product/ProductCreated.java");
  }

  @Test
  @SuppressWarnings("unchecked")
  void passesIdGenerationAndFieldsToTheTemplate() {
    singleModule();
    ArgumentCaptor<Map<String, Object>> context = ArgumentCaptor.forClass(Map.class);

    generator.generateEntity(Path.of("/p"), project(ArchitectureType.HEXAGONAL_SINGLE),
        product("UUID", List.of(new EntityField("price", "BigDecimal", false), new EntityField("stock", "int", false))));

    verify(templateRepository).processTemplate(eq("common/domain/ddd/Aggregate.java.ftl"), context.capture());
    Map<String, Object> data = context.getValue();
    assertThat(data)
        .containsEntry("packageName", "com.test.domain.model.catalog.product")
        .containsEntry("sharedPackage", "com.test.domain.model.shared")
        .containsEntry("generatesId", true)
        .containsEntry("newIdExpression", "UUID.randomUUID()")
        .containsEntry("needsUUID", true)
        .containsEntry("needsBigDecimal", true);
    assertThat((List<Map<String, Object>>) data.get("fields"))
        .extracting(f -> f.get("name") + ":" + f.get("primitive"))
        .containsExactly("price:false", "stock:true");
  }

  @Test
  @SuppressWarnings("unchecked")
  void longIdsAreGivenToCreate() {
    singleModule();
    ArgumentCaptor<Map<String, Object>> context = ArgumentCaptor.forClass(Map.class);

    generator.generateEntity(Path.of("/p"), project(ArchitectureType.HEXAGONAL_SINGLE), product("Long", List.of()));

    verify(templateRepository).processTemplate(eq("common/domain/ddd/Aggregate.java.ftl"), context.capture());
    assertThat(context.getValue()).containsEntry("generatesId", false);
  }

  @Test
  void multiModuleProjectsWriteIntoTheEntityModule() {
    var domainModule = ModuleMetadata.builder()
        .name("domain")
        .path("domain")
        .packageTypes(Map.of("model", "domain.model"))
        .build();
    StructureMetadata metadata = new StructureMetadata(
        "hexagonal-multi",
        "src/main/resources",
        Map.of("driven", "infrastructure/driven-adapters/{name}",
            "driving", "infrastructure/entry-points/{name}"),
        null, null, null, null, null,
        List.of(domainModule),
        "domain",
        null,
        null, null, null);
    when(templateRepository.loadStructureMetadata(any())).thenReturn(metadata);
    when(templateRepository.processTemplate(anyString(), anyMap())).thenReturn("class X {}");
    when(fileSystemPort.exists(any())).thenReturn(true);

    List<GeneratedFile> files = generator.generateEntity(Path.of("/p"), project(ArchitectureType.HEXAGONAL_MULTI),
        product("String", List.of()));

    assertThat(paths(files)).allMatch(p -> p.startsWith("/p/domain/"));
  }

  @Test
  void valueObjectsAndEventsGoToTheRequestedPackage() {
    singleModule();
    when(fileSystemPort.exists(any())).thenReturn(true);
    ProjectConfig config = project(ArchitectureType.HEXAGONAL_SINGLE);

    List<GeneratedFile> valueObject = generator.generateValueObject(Path.of("/p"), config,
        "com.test.domain.model", "com.test.domain.model.catalog", "Money",
        List.of(new EntityField("amount", "BigDecimal", false)));
    List<GeneratedFile> event = generator.generateDomainEvent(Path.of("/p"), config,
        "com.test.domain.model", "com.test.domain.model.catalog.product", "PriceChanged", "Product", List.of());

    assertThat(paths(valueObject)).containsExactly("/p/" + SRC + "com/test/domain/model/catalog/Money.java");
    assertThat(paths(event)).containsExactly("/p/" + SRC + "com/test/domain/model/catalog/product/PriceChanged.java");
    verify(templateRepository).processTemplate(eq("common/domain/ddd/ValueObject.java.ftl"), anyMap());
    verify(templateRepository).processTemplate(eq("common/domain/ddd/DomainEventRecord.java.ftl"), anyMap());
  }
}
