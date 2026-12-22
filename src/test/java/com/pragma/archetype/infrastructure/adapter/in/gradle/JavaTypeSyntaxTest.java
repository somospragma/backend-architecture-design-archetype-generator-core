package com.pragma.archetype.infrastructure.adapter.in.gradle;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

class JavaTypeSyntaxTest {

  @Test
  void splitsParametersButNotGenericTypes() {
    assertArrayEquals(new String[] {"execute", "Map<String,Order>", "id", "UUID", "page", "int"},
        JavaTypeSyntax.splitOutsideGenerics("execute:Map<String,Order>:id:UUID,page:int"));
  }
}
