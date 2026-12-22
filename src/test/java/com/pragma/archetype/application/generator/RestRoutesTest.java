package com.pragma.archetype.application.generator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.pragma.archetype.domain.model.adapter.Endpoint;
import com.pragma.archetype.domain.model.adapter.EndpointParameter;
import com.pragma.archetype.domain.model.adapter.HttpMethod;
import com.pragma.archetype.domain.model.adapter.ParameterType;

class RestRoutesTest {

  private final Map<String, Object> data = new HashMap<>();

  private static Endpoint endpoint(HttpMethod method, String path, String useCaseMethod, String returns,
      EndpointParameter... parameters) {
    return new Endpoint(path, method, useCaseMethod, returns, List.of(parameters));
  }

  private static EndpointParameter param(String name, ParameterType from, String type) {
    return new EndpointParameter(name, type, from);
  }

  @SuppressWarnings("unchecked")
  private List<Map<String, Object>> routes(Endpoint... endpoints) {
    RestRoutes.addTo(data, List.of(endpoints));
    return (List<Map<String, Object>>) data.get("routes");
  }

  @Test
  void usesRecordsInsteadOfDomainTypes() {
    Map<String, Object> route = routes(endpoint(HttpMethod.POST, "/orders", "place", "Order",
        param("order", ParameterType.BODY, "PlaceOrderRequest"))).get(0);

    assertEquals("PlaceOrderRequest", route.get("bodyType"));
    assertEquals("OrderResponse", route.get("responseType"));
    assertEquals("201", route.get("status"));
    assertEquals(List.of("PlaceOrderRequest"), data.get("requestRecords"));
    assertEquals(List.of("OrderResponse"), data.get("responseRecords"));
  }

  @Test
  void readsPathAndQueryParametersWithTheirTypes() {
    Map<String, Object> route = routes(endpoint(HttpMethod.GET, "/orders/{order-id}/lines/{lineId}", "find",
        "List<Line>", param("lineId", ParameterType.PATH, "UUID"), param("page", ParameterType.QUERY, "int"))).get(0);

    assertEquals(List.of(
        Map.of("name", "order-id", "variable", "orderId", "type", "String"),
        Map.of("name", "lineId", "variable", "lineId", "type", "UUID")), route.get("pathParameters"));
    assertEquals(List.of(Map.of("name", "page", "variable", "page", "type", "Integer")), route.get("queryParameters"));
    assertEquals("List<LineResponse>", route.get("responseType"));
    assertEquals(List.of("java.util.List", "java.util.UUID"), data.get("routeImports"));
    assertFalse(route.containsKey("bodyType"));
  }

  @Test
  void readsAsTextWhatIsNotOneValue() {
    Map<String, Object> route = routes(endpoint(HttpMethod.GET, "/orders", "find", "void",
        param("status", ParameterType.QUERY, "OrderStatus"), param("ids", ParameterType.QUERY, "List<UUID>"))).get(0);

    assertEquals(List.of(
        Map.of("name", "status", "variable", "status", "type", "String"),
        Map.of("name", "ids", "variable", "ids", "type", "String")), route.get("queryParameters"));
    assertEquals(List.of(), data.get("routeImports"));
  }

  @Test
  void answersWithoutBodyWhenNothingIsReturned() {
    Map<String, Object> route = routes(endpoint(HttpMethod.DELETE, "/orders/{id}", "delete", "void")).get(0);

    assertEquals("Void", route.get("responseType"));
    assertEquals("204", route.get("status"));
  }

  @Test
  void namesApartTheRoutesOfTheSameUseCaseMethod() {
    var names = routes(
        endpoint(HttpMethod.POST, "/orders", "execute", "Order"),
        endpoint(HttpMethod.PUT, "/orders/{id}", "execute", "Order"),
        endpoint(HttpMethod.PUT, "/orders/{id}/lines", "execute", "Order")).stream().map(r -> r.get("name")).toList();

    assertEquals(List.of("postExecute", "putExecute", "putExecute2"), names);
  }

  @Test
  void rejectsRoutesThatCannotWork() {
    assertRejected("at most one BODY", endpoint(HttpMethod.POST, "/a", "x", "void",
        param("one", ParameterType.BODY, "A"), param("two", ParameterType.BODY, "B")));
    assertRejected("is not in the path", endpoint(HttpMethod.GET, "/a", "x", "void",
        param("id", ParameterType.PATH, "String")));
    assertRejected("must start with /", endpoint(HttpMethod.GET, "a", "x", "void"));
    assertRejected("Endpoint repeated", endpoint(HttpMethod.GET, "/a/{id}", "x", "void"),
        endpoint(HttpMethod.GET, "/a/{name}", "y", "void"));
    assertRejected("Invalid parameter name", endpoint(HttpMethod.GET, "/a/{class}", "x", "void"));
  }

  private void assertRejected(String message, Endpoint... endpoints) {
    List<Endpoint> all = List.of(endpoints);
    var error = assertThrows(IllegalArgumentException.class, () -> RestRoutes.addTo(data, all));
    assertTrue(error.getMessage().contains(message), error.getMessage());
  }
}
