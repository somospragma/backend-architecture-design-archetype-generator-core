package com.pragma.archetype.domain.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.pragma.archetype.domain.model.bian.BianAggregate;
import com.pragma.archetype.domain.model.bian.BianCatalog;
import com.pragma.archetype.domain.model.bian.BianOperation;
import com.pragma.archetype.domain.model.bian.BianSelection;
import com.pragma.archetype.domain.model.bian.SelectedAggregate;
import com.pragma.archetype.domain.model.bian.SelectedServiceDomain;
import com.pragma.archetype.domain.model.bian.ServiceDomain;
import com.pragma.archetype.domain.model.config.ProjectConfig;
import com.pragma.archetype.domain.port.out.TemplateRepository;

/**
 * Chooses service domains, aggregates and operations of the BIAN catalog. A
 * name that does not exist is an error that lists the valid ones.
 */
public class ServiceDomainSelector {

  private final TemplateRepository templateRepository;

  public ServiceDomainSelector(TemplateRepository templateRepository) {
    this.templateRepository = templateRepository;
  }

  /**
   * The configuration with its declared service domains plus the given one, all
   * checked against the catalog. See {@link #select} for the parameters.
   *
   * @param name service domain to add, blank for none
   * @return the same configuration if there is no BIAN service domain at all
   * @throws IllegalArgumentException if something is not in the catalog
   */
  public ProjectConfig declare(ProjectConfig config, String name, List<String> aggregates, List<String> operations) {
    boolean adds = !name.isBlank();
    if (!adds && !(aggregates.isEmpty() && operations.isEmpty())) {
      throw new IllegalArgumentException("Aggregates and operations need a service domain: use --serviceDomain=<name>");
    }
    if (!adds && config.bian().isEmpty()) {
      return config;
    }
    BianSelection selection = complete(config.bian().orElse(new BianSelection(null, List.of())));
    if (adds) {
      selection = selection.with(select(name, aggregates, operations));
    }
    if (selection.serviceDomains().isEmpty()) {
      throw new IllegalArgumentException("BIAN needs a service domain: use --serviceDomain=<name> "
          + "(see listServiceDomains), or declare it in standards.bian.serviceDomains of .cleanarch.yml");
    }
    return config.withBian(selection);
  }

  /**
   * Chooses part of a service domain.
   *
   * @param name       service domain
   * @param aggregates aggregates to take. If empty, the ones the operations name;
   *                   if there are none either, the control record
   * @param operations operations to take, as {@code Aggregate.Operation}, or just
   *                   {@code Operation} when there is one aggregate. An aggregate
   *                   without any takes all of its operations
   * @throws IllegalArgumentException if something is not in the catalog
   */
  SelectedServiceDomain select(String name, List<String> aggregates, List<String> operations) {
    BianCatalog catalog = templateRepository.loadBianCatalog();
    ServiceDomain domain = templateRepository.loadServiceDomain(catalog.require(name));
    if (domain.aggregates().isEmpty()) {
      throw new IllegalArgumentException("BIAN publishes no operations for " + domain.name()
          + ", so it cannot be generated from the catalog. Use another one, or no BIAN service domain");
    }

    Map<BianAggregate, Set<String>> chosen = new LinkedHashMap<>();
    aggregates.forEach(aggregate -> chosen.put(aggregate(domain, aggregate), new LinkedHashSet<>()));
    if (chosen.isEmpty() && operations.stream().noneMatch(operation -> operation.contains("."))) {
      chosen.put(controlRecord(domain), new LinkedHashSet<>());
    }
    boolean open = chosen.isEmpty();
    for (String operation : operations) {
      int dot = operation.lastIndexOf('.');
      BianAggregate aggregate = dot < 0 ? onlyOne(open ? Set.of() : chosen.keySet(), operation)
          : aggregate(domain, operation.substring(0, dot));
      if (open) {
        chosen.putIfAbsent(aggregate, new LinkedHashSet<>());
      } else if (!chosen.containsKey(aggregate)) {
        throw new IllegalArgumentException("The operation " + operation + " is of an aggregate that is not chosen. "
            + "Add " + aggregate.name() + " to the aggregates");
      }
      chosen.get(aggregate).add(operation(aggregate, operation.substring(dot + 1)));
    }

    // Always in the order of the catalog, whatever order they were written in
    return new SelectedServiceDomain(domain.name(), chosen.entrySet().stream()
        .sorted(Comparator.comparingInt(entry -> domain.aggregates().indexOf(entry.getKey())))
        .map(entry -> new SelectedAggregate(entry.getKey().name(), entry.getKey().operations().stream()
            .map(BianOperation::name)
            .filter(operation -> entry.getValue().isEmpty() || entry.getValue().contains(operation))
            .toList()))
        .toList());
  }

  /** Checks a declared selection, completing the aggregates and operations it leaves out. */
  private BianSelection complete(BianSelection declared) {
    String version = templateRepository.loadBianCatalog().version();
    if (declared.version() != null && !declared.version().equals(version)) {
      throw new IllegalArgumentException("BIAN " + declared.version() + " is not available: the catalog is " + version);
    }
    BianSelection result = new BianSelection(version, List.of());
    for (SelectedServiceDomain domain : declared.serviceDomains()) {
      List<String> operations = new ArrayList<>();
      domain.aggregates().forEach(aggregate -> aggregate.operations()
          .forEach(operation -> operations.add(aggregate.name() + "." + operation)));
      result = result.with(select(domain.name(),
          domain.aggregates().stream().map(SelectedAggregate::name).toList(), operations));
    }
    return result;
  }

  private static BianAggregate controlRecord(ServiceDomain domain) {
    return domain.aggregates().stream().filter(aggregate -> aggregate.type() == BianAggregate.Type.CR).findFirst()
        .orElseThrow(() -> new IllegalArgumentException(domain.name()
            + " has no control record, so choose its aggregates. " + validValues(domain)));
  }

  private static BianAggregate onlyOne(Set<BianAggregate> chosen, String operation) {
    if (chosen.size() != 1) {
      throw new IllegalArgumentException(
          "Say which aggregate the operation " + operation + " is of: <Aggregate>." + operation);
    }
    return chosen.iterator().next();
  }

  private static BianAggregate aggregate(ServiceDomain domain, String name) {
    return domain.aggregates().stream()
        .filter(aggregate -> aggregate.name().equalsIgnoreCase(name) || aggregate.officialName().equalsIgnoreCase(name))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException(
            domain.name() + " has no aggregate '" + name + "'. " + validValues(domain)));
  }

  private static String operation(BianAggregate aggregate, String name) {
    return aggregate.operations().stream().map(BianOperation::name).filter(name::equalsIgnoreCase).findFirst()
        .orElseThrow(() -> new IllegalArgumentException(aggregate.name() + " has no operation '" + name + "'. "
            + "Valid values: " + names(aggregate.operations(), BianOperation::name)));
  }

  private static String validValues(ServiceDomain domain) {
    return "Valid values: " + names(domain.aggregates(), BianAggregate::name);
  }

  private static <T> String names(List<T> items, Function<T, String> name) {
    return items.stream().map(name).collect(Collectors.joining(", "));
  }
}
