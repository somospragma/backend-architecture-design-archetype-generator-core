package com.pragma.archetype.infrastructure.adapter.in.gradle;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import com.pragma.archetype.domain.model.bian.BianAggregate;
import com.pragma.archetype.domain.model.bian.BianCatalog;
import com.pragma.archetype.domain.model.bian.BianOperation;
import com.pragma.archetype.domain.model.bian.BianSelection;
import com.pragma.archetype.domain.model.bian.ServiceDomain;
import com.pragma.archetype.domain.model.bian.ServiceDomainSummary;

/** What the BIAN catalog commands print, line by line. */
final class BianCatalogText {

  private static final int MAX_DESCRIPTION = 110;

  private BianCatalogText() {
    // Utility class
  }

  /** The service domains that match, or all of them if there is no search. */
  static List<String> list(BianCatalog catalog, String search) {
    boolean all = search.isBlank();
    List<ServiceDomainSummary> found = all ? catalog.serviceDomains() : catalog.search(search);
    List<String> lines = new ArrayList<>();
    if (found.isEmpty()) {
      lines.add("No BIAN service domain matches '" + search.trim() + "'. Names and descriptions are in English.");
      return lines;
    }
    lines.add("BIAN " + catalog.version() + " service domains"
        + (all ? "" : " that match '" + search.trim() + "'") + " (" + found.size() + "):");
    for (ServiceDomainSummary domain : found) {
      String description = domain.aggregates().isEmpty()
          ? "(BIAN publishes no operations) " + domain.description()
          : domain.description();
      lines.add("  • " + domain.name() + (description.isBlank() ? "" : " - " + shorten(description.trim())));
    }
    lines.add("");
    if (all) {
      lines.add("Search:  listServiceDomains --search=<words>");
    }
    lines.add("Details: showServiceDomain --name=<name>");
    return lines;
  }

  /** A service domain with its aggregates, operations and routes. */
  static List<String> show(String version, ServiceDomain domain) {
    List<String> lines = new ArrayList<>();
    lines.add(domain.name() + " (BIAN " + version + ")");
    if (!domain.description().isBlank()) {
      lines.add(domain.description());
    }
    lines.add("");
    if (domain.aggregates().isEmpty()) {
      lines.add("BIAN publishes no operations for this service domain, so it cannot be generated from the catalog.");
      return lines;
    }
    if (domain.aggregates().stream().noneMatch(aggregate -> aggregate.type() == BianAggregate.Type.CR)) {
      lines.add("BIAN publishes no control record for it, only behavior qualifiers.");
      lines.add("");
    }
    lines.add("Aggregates (CR: control record, the main one; BQ: behavior qualifier):");
    for (BianAggregate aggregate : domain.aggregates()) {
      String official = aggregate.officialName().equals(aggregate.name())
          ? ""
          : " (in BIAN: " + aggregate.officialName() + ")";
      lines.add("  " + aggregate.type() + " " + aggregate.name() + official);
      aggregate.operations().forEach(operation -> lines.addAll(operation(operation)));
    }
    String isoTypes = domain.aggregates().stream().flatMap(aggregate -> aggregate.operations().stream())
        .flatMap(operation -> operation.iso20022Types().stream()).distinct().sorted()
        .collect(Collectors.joining(", "));
    if (!isoTypes.isEmpty()) {
      lines.add("");
      lines.add("ISO 20022 types it uses: " + isoTypes);
    }
    return lines;
  }

  /** What a project implements, with the command that generates its aggregates. */
  static List<String> selection(BianSelection selection) {
    List<String> lines = new ArrayList<>();
    lines.add("BIAN " + selection.version() + ":");
    selection.serviceDomains().forEach(domain -> {
      lines.add("  " + domain.name());
      domain.aggregates().forEach(aggregate -> lines.add(
          "    - " + aggregate.name() + ": " + String.join(", ", aggregate.operations())));
    });
    lines.add("  Generate each aggregate with: generateEntity --name=<aggregate> --fields=<name:Type,...>");
    return lines;
  }

  private static List<String> operation(BianOperation operation) {
    return List.of(
        "     - " + operation.name() + (operation.summary().isEmpty() ? "" : ": " + operation.summary()),
        "       " + operation.method() + " " + operation.path());
  }

  private static String shorten(String text) {
    if (text.length() <= MAX_DESCRIPTION) {
      return text;
    }
    int end = text.lastIndexOf(' ', MAX_DESCRIPTION);
    return text.substring(0, end > 0 ? end : MAX_DESCRIPTION) + "...";
  }
}
