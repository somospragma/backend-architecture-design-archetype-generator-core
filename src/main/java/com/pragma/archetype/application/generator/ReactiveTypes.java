package com.pragma.archetype.application.generator;

import java.util.List;
import java.util.Set;
import java.util.function.Function;

/** Return types of a reactive project: one value is a {@code Mono}, a collection a {@code Flux}. */
final class ReactiveTypes {

  private static final String MONO = "Mono";
  private static final String FLUX = "Flux";
  private static final Set<String> MANY = Set.of("List", "Set", "Collection", FLUX);
  private static final Set<String> ONE = Set.of("Optional", MONO);

  private ReactiveTypes() {
  }

  static boolean isReactive(String name) {
    return MONO.equals(name) || FLUX.equals(name);
  }

  static String render(JavaTypes.Type type, Function<String, JavaTypes.Reference> references, Set<String> imports) {
    boolean many = MANY.contains(type.name()) && type.arraySuffix().isEmpty();
    boolean unwrap = many || ONE.contains(type.name());
    JavaTypes.Type value = type;
    if (unwrap) {
      value = type.arguments().isEmpty()
          ? new JavaTypes.Type("Object", List.of(), "")
          : type.arguments().get(0);
    }
    String publisher = many ? FLUX : MONO;
    imports.add("reactor.core.publisher." + publisher);
    return publisher + "<" + JavaTypes.renderBoxed(value, references, imports) + ">";
  }
}
