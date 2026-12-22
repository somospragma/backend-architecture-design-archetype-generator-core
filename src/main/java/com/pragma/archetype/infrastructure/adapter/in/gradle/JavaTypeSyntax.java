package com.pragma.archetype.infrastructure.adapter.in.gradle;

/** Splits the {@code name:Type} options of the tasks without breaking generic types. */
final class JavaTypeSyntax {

  private JavaTypeSyntax() {
  }

  /** Splits on ":" and on the commas that are not inside {@code <...>}. */
  static String[] splitOutsideGenerics(String text) {
    StringBuilder normalized = new StringBuilder(text.length());
    int depth = 0;
    for (char c : text.toCharArray()) {
      if (c == '<') {
        depth++;
      } else if (c == '>') {
        depth--;
      }
      normalized.append(c == ',' && depth == 0 ? ':' : c);
    }
    return normalized.toString().split(":");
  }
}
