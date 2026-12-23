package com.pragma.archetype.domain.model.bian;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What a project implements of BIAN, as {@code standards.bian} declares it in
 * .cleanarch.yml:
 *
 * <pre>
 * version: "14.0"
 * serviceDomains:
 *   - name: PaymentOrderInitiation
 *     aggregates:
 *       - name: OrderInitiation
 *         operations: [Exchange]
 * </pre>
 *
 * @param version        BIAN release, null if it is not declared
 * @param serviceDomains service domains of the project
 */
public record BianSelection(String version, List<SelectedServiceDomain> serviceDomains) {

  /** Name of the standard in .cleanarch.yml. */
  public static final String STANDARD = "bian";

  private static final String VERSION_KEY = "version";
  private static final String SERVICE_DOMAINS_KEY = "serviceDomains";
  private static final String AGGREGATES_KEY = "aggregates";
  private static final String OPERATIONS_KEY = "operations";
  private static final String NAME_KEY = "name";

  public BianSelection {
    serviceDomains = List.copyOf(serviceDomains);
  }

  /** Reads the settings of the standard. */
  public static BianSelection fromSettings(Map<String, Object> settings) {
    List<SelectedServiceDomain> domains = new ArrayList<>();
    for (Map<?, ?> domain : named(settings, SERVICE_DOMAINS_KEY)) {
      List<SelectedAggregate> aggregates = named(domain, AGGREGATES_KEY).stream()
          .map(aggregate -> new SelectedAggregate(String.valueOf(aggregate.get(NAME_KEY)),
              list(aggregate, OPERATIONS_KEY).stream().map(String::valueOf).toList()))
          .toList();
      domains.add(new SelectedServiceDomain(String.valueOf(domain.get(NAME_KEY)), aggregates));
    }
    Object version = settings.get(VERSION_KEY);
    return new BianSelection(version == null ? null : String.valueOf(version), domains);
  }

  /** The settings with this selection, keeping the ones it does not know. */
  public Map<String, Object> toSettings(Map<String, Object> current) {
    Map<String, Object> settings = new LinkedHashMap<>(current);
    settings.put(VERSION_KEY, version);
    settings.put(SERVICE_DOMAINS_KEY, serviceDomains.stream().map(domain -> entry(domain.name(), AGGREGATES_KEY,
        domain.aggregates().stream()
            .map(aggregate -> entry(aggregate.name(), OPERATIONS_KEY, new ArrayList<>(aggregate.operations())))
            .toList()))
        .toList());
    return settings;
  }

  /** This selection with the service domain added, or merged if it is already there. */
  public BianSelection with(SelectedServiceDomain added) {
    List<SelectedServiceDomain> updated = new ArrayList<>(serviceDomains);
    for (int i = 0; i < updated.size(); i++) {
      if (updated.get(i).name().equals(added.name())) {
        updated.set(i, updated.get(i).merge(added));
        return new BianSelection(version, updated);
      }
    }
    updated.add(added);
    return new BianSelection(version, updated);
  }

  /** The service domain that has the aggregate, if there is only one. */
  public Optional<SelectedServiceDomain> ownerOf(String aggregateName) {
    List<SelectedServiceDomain> owners = serviceDomains.stream()
        .filter(domain -> domain.aggregates().stream().anyMatch(aggregate -> aggregate.name().equals(aggregateName)))
        .toList();
    return owners.size() == 1 ? Optional.of(owners.get(0)) : Optional.empty();
  }

  private static Map<String, Object> entry(String name, String key, List<?> values) {
    Map<String, Object> entry = new LinkedHashMap<>();
    entry.put(NAME_KEY, name);
    entry.put(key, values);
    return entry;
  }

  private static List<Map<?, ?>> named(Map<?, ?> settings, String key) {
    List<Map<?, ?>> result = new ArrayList<>();
    for (Object item : list(settings, key)) {
      if (!(item instanceof Map<?, ?> map) || map.get(NAME_KEY) == null) {
        throw new IllegalArgumentException(
            "Invalid .cleanarch.yml: each entry of '" + key + "' in standards.bian needs a 'name'");
      }
      result.add(map);
    }
    return result;
  }

  private static List<?> list(Map<?, ?> settings, String key) {
    Object value = settings.get(key);
    if (value == null) {
      return List.of();
    }
    if (!(value instanceof List<?> list)) {
      throw new IllegalArgumentException("Invalid .cleanarch.yml: '" + key + "' in standards.bian must be a list");
    }
    return list;
  }
}
