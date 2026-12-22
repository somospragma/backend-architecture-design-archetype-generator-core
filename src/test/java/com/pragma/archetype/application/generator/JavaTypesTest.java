package com.pragma.archetype.application.generator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class JavaTypesTest {

  private final Set<String> imports = new TreeSet<>();

  private static JavaTypes.Reference order(String name) {
    return "Order".equals(name)
        ? new JavaTypes.Reference(name, "com.test.domain.model.orders.order.Order")
        : new JavaTypes.Reference("Object", null);
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', value = {
      "String|String", "int|int", "byte[]|byte[]", "List<int>|List<Integer>",
      "Map<String, List<Order>>|Map<String, List<Order>>", "Unknown<String>|Object",
      "Unknown[]|Object[]", "com.acme.Thing|com.acme.Thing"})
  void rendersTypes(String text, String expected) {
    assertEquals(expected, JavaTypes.render(JavaTypes.parse(text), JavaTypesTest::order, imports));
  }

  @Test
  void collectsImports() {
    JavaTypes.render(JavaTypes.parse("Map<UUID, Order>"), JavaTypesTest::order, imports);

    assertEquals(Set.of("java.util.Map", "java.util.UUID", "com.test.domain.model.orders.order.Order"), imports);
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "List<", "<String>", "Order; class X", "List<Order", "1Order"})
  void rejectsWhatIsNotAType(String text) {
    assertThrows(IllegalArgumentException.class, () -> JavaTypes.parse(text));
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', value = {
      "Order|Mono<Order>", "void|Mono<Void>", "int|Mono<Integer>", "Optional<Order>|Mono<Order>",
      "List<Order>|Flux<Order>", "List|Flux<Object>", "Flux<Order>|Flux<Order>", "Mono<Order>|Mono<Order>",
      "Map<String, Order>|Mono<Map<String, Order>>"})
  void wrapsReturnTypesInReactiveProjects(String text, String expected) {
    assertEquals(expected, ReactiveTypes.render(JavaTypes.parse(text), JavaTypesTest::order, imports));
  }

  @Test
  void doesNotImportTheCollectionAFluxReplaces() {
    ReactiveTypes.render(JavaTypes.parse("List<String>"), JavaTypesTest::order, imports);

    assertEquals(List.of("reactor.core.publisher.Flux"), List.copyOf(imports));
  }
}
