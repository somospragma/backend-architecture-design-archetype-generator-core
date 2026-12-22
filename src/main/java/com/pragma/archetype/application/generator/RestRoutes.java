package com.pragma.archetype.application.generator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.lang.model.SourceVersion;

import com.pragma.archetype.domain.model.adapter.Endpoint;
import com.pragma.archetype.domain.model.adapter.EndpointParameter;
import com.pragma.archetype.domain.model.adapter.ParameterType;

/**
 * Template data of a REST adapter: one route per endpoint, plus the request
 * and response records they use. The API has its own records instead of the
 * domain classes, so the domain can change without breaking its clients.
 */
final class RestRoutes {

  private static final Pattern PATH_VARIABLE = Pattern.compile("\\{([^/{}]+)}");
  private static final Pattern RECORD_SUFFIX = Pattern.compile("(?<=.)(Request|Response|DTO|Dto)$");

  private static final String TEXT = "String";
  private static final Set<String> READ_FROM_TEXT = Set.of(
      "Boolean", "Byte", "Short", "Integer", "Long", "Float", "Double", "BigDecimal", "BigInteger", "UUID",
      "Instant", "LocalDate", "LocalDateTime", "LocalTime", "OffsetDateTime", "ZonedDateTime", "Duration");

  private final Set<String> imports = new TreeSet<>();
  private final Set<String> requests = new TreeSet<>();
  private final Set<String> responses = new TreeSet<>();
  private final List<Map<String, Object>> routes = new ArrayList<>();

  private RestRoutes() {
  }

  static void addTo(Map<String, Object> data, List<Endpoint> endpoints) {
    RestRoutes result = new RestRoutes();
    Map<String, Integer> uses = new HashMap<>();
    endpoints.forEach(endpoint -> uses.merge(endpoint.useCaseMethod(), 1, Integer::sum));
    Set<String> addresses = new HashSet<>();
    Set<String> handlers = new HashSet<>();
    for (Endpoint endpoint : endpoints) {
      String address = endpoint.method() + " " + PATH_VARIABLE.matcher(endpoint.path()).replaceAll("{}");
      if (!addresses.add(address)) {
        throw new IllegalArgumentException(
            "Endpoint repeated: " + endpoint.method() + " " + endpoint.path());
      }
      // Two endpoints may call the same use case method: tell them apart by verb
      String handler = endpoint.useCaseMethod();
      if (uses.get(handler) > 1) {
        handler = endpoint.method().name().toLowerCase(Locale.ROOT) + capitalize(handler);
      }
      String unique = handler;
      for (int i = 2; !handlers.add(unique); i++) {
        unique = handler + i;
      }
      result.routes.add(result.route(endpoint, unique));
    }
    data.put("routes", result.routes);
    data.put("routeImports", List.copyOf(result.imports));
    data.put("requestRecords", List.copyOf(result.requests));
    data.put("responseRecords", List.copyOf(result.responses));
  }

  private Map<String, Object> route(Endpoint endpoint, String handler) {
    if (!endpoint.path().startsWith("/")) {
      throw new IllegalArgumentException("Endpoint path must start with /: " + endpoint.path());
    }
    Map<String, String> pathVariables = new LinkedHashMap<>();
    Matcher matcher = PATH_VARIABLE.matcher(endpoint.path());
    while (matcher.find()) {
      pathVariables.put(matcher.group(1), TEXT);
    }

    List<Map<String, Object>> query = new ArrayList<>();
    String bodyType = null;
    for (EndpointParameter parameter : endpoint.parameters()) {
      if (parameter.paramType() == ParameterType.PATH) {
        if (pathVariables.replace(parameter.name(), simple(parameter)) == null) {
          throw new IllegalArgumentException("Path parameter " + parameter.name()
              + " is not in the path " + endpoint.path());
        }
      } else if (parameter.paramType() == ParameterType.QUERY) {
        query.add(parameter(parameter.name(), simple(parameter)));
      } else if (bodyType != null) {
        throw new IllegalArgumentException("An endpoint has at most one BODY parameter: "
            + endpoint.method() + " " + endpoint.path());
      } else {
        bodyType = JavaTypes.renderBoxed(JavaTypes.parse(parameter.type()),
            name -> recordFor(name, "Request", requests), imports);
      }
    }

    JavaTypes.Type returned = JavaTypes.parse(endpoint.returnType());
    boolean empty = "void".equalsIgnoreCase(returned.name());

    Map<String, Object> route = new HashMap<>();
    route.put("path", endpoint.path());
    route.put("method", endpoint.method().name());
    route.put("name", handler);
    route.put("useCaseMethod", endpoint.useCaseMethod());
    route.put("pathParameters", pathVariables.entrySet().stream()
        .map(variable -> parameter(variable.getKey(), variable.getValue())).toList());
    route.put("queryParameters", query);
    if (bodyType != null) {
      route.put("bodyType", bodyType);
    }
    route.put("responseType", empty ? "Void"
        : JavaTypes.renderBoxed(returned, name -> recordFor(name, "Response", responses), imports));
    route.put("status", switch (endpoint.method()) {
      case POST -> empty ? "204" : "201";
      default -> empty ? "204" : "200";
    });
    return route;
  }

  /** Path and query parameters hold one value; types that cannot be read from text stay as text. */
  private String simple(EndpointParameter parameter) {
    JavaTypes.Type type = JavaTypes.parse(parameter.type());
    Set<String> typeImports = new TreeSet<>();
    String rendered = JavaTypes.renderBoxed(type, name -> new JavaTypes.Reference(TEXT, null), typeImports);
    if (!READ_FROM_TEXT.contains(rendered)) {
      return TEXT;
    }
    imports.addAll(typeImports);
    return rendered;
  }

  private static JavaTypes.Reference recordFor(String type, String suffix, Set<String> records) {
    String name = RECORD_SUFFIX.matcher(type).replaceFirst("") + suffix;
    records.add(name);
    return new JavaTypes.Reference(name, null);
  }

  private static Map<String, Object> parameter(String name, String type) {
    StringBuilder variable = new StringBuilder();
    for (String word : name.split("\\W+")) {
      variable.append(variable.isEmpty() ? word : capitalize(word));
    }
    if (!SourceVersion.isName(variable)) {
      throw new IllegalArgumentException("Invalid parameter name: " + name);
    }
    return Map.of("name", name, "variable", variable.toString(), "type", type);
  }

  private static String capitalize(String text) {
    return text.isEmpty() ? text : text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1);
  }
}
