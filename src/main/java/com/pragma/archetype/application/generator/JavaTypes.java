package com.pragma.archetype.application.generator;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Reads the Java types written in command options ({@code List<Order>},
 * {@code UUID}, {@code byte[]}...) and turns them into source code plus the
 * imports it needs.
 */
final class JavaTypes {

  private static final Map<String, String> IMPORTED = Map.ofEntries(
      Map.entry("BigDecimal", "java.math.BigDecimal"),
      Map.entry("BigInteger", "java.math.BigInteger"),
      Map.entry("Instant", "java.time.Instant"),
      Map.entry("LocalDate", "java.time.LocalDate"),
      Map.entry("LocalDateTime", "java.time.LocalDateTime"),
      Map.entry("LocalTime", "java.time.LocalTime"),
      Map.entry("OffsetDateTime", "java.time.OffsetDateTime"),
      Map.entry("ZonedDateTime", "java.time.ZonedDateTime"),
      Map.entry("Duration", "java.time.Duration"),
      Map.entry("UUID", "java.util.UUID"),
      Map.entry("List", "java.util.List"),
      Map.entry("Set", "java.util.Set"),
      Map.entry("Collection", "java.util.Collection"),
      Map.entry("Map", "java.util.Map"),
      Map.entry("Optional", "java.util.Optional"));

  private static final Map<String, String> BOXED = Map.of(
      "boolean", "Boolean", "char", "Character", "byte", "Byte", "short", "Short",
      "int", "Integer", "long", "Long", "float", "Float", "double", "Double", "void", "Void");

  private static final Set<String> JAVA_LANG = Set.of(
      "String", "Object", "Number", "Boolean", "Character", "Byte", "Short",
      "Integer", "Long", "Float", "Double", "Void");

  private JavaTypes() {
  }

  /** A type split into its name and type arguments. */
  record Type(String name, List<Type> arguments, String arraySuffix) {
  }

  /** What a name that is not a JDK type is written as, and its import (null when it needs none). */
  record Reference(String name, String importName) {
  }

  static boolean isJdkType(String name) {
    return IMPORTED.containsKey(name) || JAVA_LANG.contains(name) || BOXED.containsKey(name);
  }

  static Type parse(String text) {
    String type = text.trim();
    int arrayStart = type.indexOf('[');
    String arraySuffix = "";
    if (arrayStart > 0 && type.endsWith("]")) {
      arraySuffix = type.substring(arrayStart).replace(" ", "");
      type = type.substring(0, arrayStart).trim();
    }
    int open = type.indexOf('<');
    if (open < 0) {
      if (!type.matches("[A-Za-z_$][\\w$]*+(?:\\.[A-Za-z_$][\\w$]*+)*+")) {
        throw new IllegalArgumentException("Invalid type: " + text);
      }
      return new Type(type, List.of(), arraySuffix);
    }
    if (open == 0 || !type.endsWith(">")) {
      throw new IllegalArgumentException("Invalid type: " + text);
    }
    List<Type> arguments = splitTopLevel(type.substring(open + 1, type.length() - 1), ',').stream()
        .map(JavaTypes::parse)
        .toList();
    return new Type(type.substring(0, open).trim(), arguments, arraySuffix);
  }

  /** Splits on a separator, leaving alone the ones inside {@code <...>}. */
  static List<String> splitTopLevel(String text, char separator) {
    List<String> parts = new ArrayList<>();
    int depth = 0;
    int start = 0;
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if (c == '<') {
        depth++;
      } else if (c == '>') {
        depth--;
      } else if (c == separator && depth == 0) {
        parts.add(text.substring(start, i));
        start = i + 1;
      }
    }
    parts.add(text.substring(start));
    return parts;
  }

  /**
   * Source code of a type.
   *
   * @param references how to write the names that are not JDK types
   * @param imports    receives the imports the source code needs
   */
  static String render(Type type, Function<String, Reference> references, Set<String> imports) {
    String name = type.name();
    if (IMPORTED.containsKey(name)) {
      imports.add(IMPORTED.get(name));
    } else if (!isJdkType(name) && !name.contains(".")) {
      Reference reference = references.apply(name);
      Optional.ofNullable(reference.importName()).ifPresent(imports::add);
      return reference.name() + type.arraySuffix();
    }
    if (type.arguments().isEmpty()) {
      return name + type.arraySuffix();
    }
    String arguments = String.join(", ", type.arguments().stream()
        .map(argument -> renderBoxed(argument, references, imports))
        .toList());
    return name + "<" + arguments + ">" + type.arraySuffix();
  }

  /** Like {@link #render}, with the wrapper class of a primitive: type arguments need it. */
  static String renderBoxed(Type type, Function<String, Reference> references, Set<String> imports) {
    String rendered = render(type, references, imports);
    return BOXED.getOrDefault(rendered, rendered);
  }

  /** Names used by a type, its arguments included. */
  static List<String> names(Type type) {
    List<String> names = new ArrayList<>(List.of(type.name()));
    type.arguments().forEach(argument -> names.addAll(names(argument)));
    return names;
  }
}
