package com.pragma.archetype.domain.model.bian;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/** The service domains of a BIAN release. */
public record BianCatalog(String version, List<ServiceDomainSummary> serviceDomains) {

  private static final int MAX_SUGGESTIONS = 5;

  public BianCatalog {
    serviceDomains = List.copyOf(serviceDomains);
  }

  /**
   * Service domains that contain every word of the text, ignoring case and
   * plurals. The ones that match by name come first, then the ones that match by
   * description or aggregate.
   */
  public List<ServiceDomainSummary> search(String text) {
    List<String> words = Stream.of(text.trim().split("\\s+")).map(BianCatalog::singular).toList();
    List<ServiceDomainSummary> byName = serviceDomains.stream()
        .filter(domain -> containsAll(domain.name() + " " + domain.title(), words)).toList();
    Stream<ServiceDomainSummary> byContent = serviceDomains.stream()
        .filter(domain -> !byName.contains(domain))
        .filter(domain -> containsAll(String.join(" ", domain.name(), domain.title(), domain.description(),
            String.join(" ", domain.aggregates())), words));
    return Stream.concat(byName.stream(), byContent).toList();
  }

  /** The service domain with that name or title, ignoring case, spaces and hyphens. */
  public Optional<ServiceDomainSummary> find(String name) {
    String key = key(name);
    return serviceDomains.stream().filter(domain -> key(domain.name()).equals(key)).findFirst();
  }

  /**
   * The service domain with that name or title.
   *
   * @throws IllegalArgumentException if there is none, suggesting similar names
   */
  public ServiceDomainSummary require(String name) {
    return find(name).orElseThrow(() -> {
      List<String> suggestions = suggestions(name);
      return new IllegalArgumentException("BIAN " + version + " has no service domain '" + name.trim() + "'. "
          + (suggestions.isEmpty()
              ? "Search with: listServiceDomains --search=<words>"
              : "Did you mean " + String.join(", ", suggestions) + "?"));
    });
  }

  /** Names similar to one that does not exist, the closest first. */
  public List<String> suggestions(String name) {
    String key = key(name);
    if (key.isEmpty()) {
      return List.of();
    }
    int tolerance = Math.max(2, key.length() / 4);
    return serviceDomains.stream().map(ServiceDomainSummary::name)
        .filter(candidate -> key(candidate).contains(key) || distance(key, key(candidate)) <= tolerance)
        .sorted(Comparator.comparingInt(candidate -> distance(key, key(candidate))))
        .limit(MAX_SUGGESTIONS)
        .toList();
  }

  private static boolean containsAll(String text, List<String> words) {
    String lower = text.toLowerCase(Locale.ROOT);
    return words.stream().allMatch(lower::contains);
  }

  private static String singular(String word) {
    String lower = word.toLowerCase(Locale.ROOT);
    return lower.length() > 3 && lower.endsWith("s") && !lower.endsWith("ss")
        ? lower.substring(0, lower.length() - 1)
        : lower;
  }

  private static String key(String name) {
    return name.replaceAll("[^A-Za-z0-9]", "").toLowerCase(Locale.ROOT);
  }

  /** Levenshtein distance: single letter changes that turn one word into the other. */
  private static int distance(String from, String to) {
    int[] previous = new int[to.length() + 1];
    for (int j = 0; j <= to.length(); j++) {
      previous[j] = j;
    }
    for (int i = 1; i <= from.length(); i++) {
      int[] current = new int[to.length() + 1];
      current[0] = i;
      for (int j = 1; j <= to.length(); j++) {
        int change = previous[j - 1] + (from.charAt(i - 1) == to.charAt(j - 1) ? 0 : 1);
        current[j] = Math.min(change, Math.min(previous[j], current[j - 1]) + 1);
      }
      previous = current;
    }
    return previous[to.length()];
  }
}
