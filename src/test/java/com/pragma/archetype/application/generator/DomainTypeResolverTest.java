package com.pragma.archetype.application.generator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.pragma.archetype.domain.model.structure.StructureMetadata;
import com.pragma.archetype.domain.model.usecase.UseCaseConfig.MethodParameter;
import com.pragma.archetype.domain.model.usecase.UseCaseConfig.UseCaseMethod;

class DomainTypeResolverTest {

  @TempDir
  Path project;

  private final StructureMetadata structure = mock(StructureMetadata.class);

  @BeforeEach
  void setUp() {
    when(structure.modulePathForPackageType("model")).thenReturn("domain");
    when(structure.getSourceDirectory()).thenReturn("src/main/java");
    when(structure.packageForType("", "model")).thenReturn(".domain.model");
  }

  private void declare(String packageName, String type) throws IOException {
    Path folder = project.resolve("domain/src/main/java").resolve(packageName.replace('.', '/'));
    Files.createDirectories(folder);
    Files.writeString(folder.resolve(type + ".java"), "package " + packageName + ";");
  }

  @Test
  void findsTypesOfTheDomainModel() throws IOException {
    declare("com.test.domain.model.orders.order", "Order");
    declare("com.test.domain.model", "Customer");

    DomainTypeResolver resolver = new DomainTypeResolver(project, structure);

    assertEquals("com.test.domain.model.orders.order.Order", resolver.reference("Order").importName());
    assertEquals("com.test.domain.model.Customer", resolver.reference("Customer").importName());
  }

  @Test
  void ignoresTypesOutsideTheModel() throws IOException {
    declare("com.test.domain.ports", "IOrderGateway");

    JavaTypes.Reference reference = new DomainTypeResolver(project, structure).reference("IOrderGateway");

    assertEquals("Object", reference.name());
    assertNull(reference.importName());
  }

  @Test
  void asksForThePackageWhenTheNameIsAmbiguous() throws IOException {
    declare("com.test.domain.model.orders", "Status");
    declare("com.test.domain.model.payments", "Status");
    DomainTypeResolver resolver = new DomainTypeResolver(project, structure);

    IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> resolver.reference("Status"));

    assertTrue(error.getMessage().contains("com.test.domain.model.orders.Status"));
  }

  @Test
  void listsTheTypesTheProjectDoesNotHave() throws IOException {
    declare("com.test.domain.model.orders.order", "Order");
    var method = new UseCaseMethod("execute", "Flux<Order>", List.of(
        new MethodParameter("data", "List<OrderData>"),
        new MethodParameter("id", "UUID"),
        new MethodParameter("other", "com.acme.Thing")));

    assertEquals(List.of("OrderData"),
        new DomainTypeResolver(project, structure).missingTypes(List.of(method)));
  }
}
