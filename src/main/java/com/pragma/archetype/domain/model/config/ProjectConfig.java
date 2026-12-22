package com.pragma.archetype.domain.model.config;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import com.pragma.archetype.domain.model.ddd.AggregateDefinition;
import com.pragma.archetype.domain.model.ddd.BoundedContext;
import com.pragma.archetype.domain.model.project.ArchitectureType;
import com.pragma.archetype.domain.model.project.Framework;
import com.pragma.archetype.domain.model.project.Paradigm;

import lombok.Builder;

/**
 * Configuration for a clean architecture project.
 * Uses Java 21 record for immutability and conciseness.
 */
@Builder(toBuilder = true)
public record ProjectConfig(
    String name,
    String basePackage,
    ArchitectureType architecture,
    Paradigm paradigm,
    Framework framework,
    String pluginVersion,
    LocalDateTime createdAt,
    boolean adaptersAsModules,
    Map<String, String> dependencyOverrides,
    List<BoundedContext> boundedContexts,
    Map<String, Map<String, Object>> standards) {

  private static final String ENABLED = "enabled";
  private static final String DEFAULT_PLUGIN_VERSION = "0.1.0-SNAPSHOT";

  /**
   * Compact constructor with validation.
   */
  public ProjectConfig {
    Objects.requireNonNull(name, "Project name cannot be null");
    Objects.requireNonNull(basePackage, "Base package cannot be null");
    Objects.requireNonNull(architecture, "Architecture type cannot be null");
    Objects.requireNonNull(paradigm, "Paradigm cannot be null");
    Objects.requireNonNull(framework, "Framework cannot be null");

    if (pluginVersion == null || pluginVersion.isBlank()) {
      pluginVersion = DEFAULT_PLUGIN_VERSION;
    }

    if (name.isBlank()) {
      throw new IllegalArgumentException("Project name cannot be blank");
    }

    if (!isValidPackageName(basePackage)) {
      throw new IllegalArgumentException("Invalid package name: " + basePackage);
    }

    if (createdAt == null) {
      createdAt = LocalDateTime.now();
    }

    if (dependencyOverrides == null) {
      dependencyOverrides = Map.of();
    }

    boundedContexts = boundedContexts == null ? List.of() : List.copyOf(boundedContexts);
    standards = standards == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(standards));
  }

  /** Standards the project uses: the declared ones, except those with {@code enabled: false}. */
  public Set<String> activeStandards() {
    Set<String> active = new LinkedHashSet<>();
    standards.forEach((standard, settings) -> {
      if (!Boolean.FALSE.equals(settings.get(ENABLED))) {
        active.add(standard);
      }
    });
    return active;
  }

  /** This configuration with the standard enabled, keeping its other settings. */
  public ProjectConfig withStandard(String standard) {
    Map<String, Map<String, Object>> updated = new LinkedHashMap<>(standards);
    Map<String, Object> settings = new LinkedHashMap<>(updated.getOrDefault(standard, Map.of()));
    settings.put(ENABLED, true);
    updated.put(standard, settings);
    return toBuilder().standards(updated).build();
  }

  /** Context that declares the aggregate, if any. */
  public Optional<BoundedContext> contextOfAggregate(String aggregateName) {
    return boundedContexts.stream()
        .filter(context -> context.findAggregate(aggregateName).isPresent())
        .findFirst();
  }

  /** This configuration with the aggregate declared in the context (created if missing). */
  public ProjectConfig withAggregate(String contextName, AggregateDefinition aggregate) {
    List<BoundedContext> updated = new ArrayList<>();
    boolean found = false;
    for (BoundedContext context : boundedContexts) {
      if (context.name().equals(contextName)) {
        updated.add(context.withAggregate(aggregate));
        found = true;
      } else {
        updated.add(context);
      }
    }
    if (!found) {
      updated.add(new BoundedContext(contextName, List.of(aggregate)));
    }
    return toBuilder().boundedContexts(updated).build();
  }

  /**
   * Validates Java package name format.
   */
  private static boolean isValidPackageName(String packageName) {
    if (packageName == null || packageName.isBlank()) {
      return false;
    }

    String[] parts = packageName.split("\\.");
    for (String part : parts) {
      if (!part.matches("[a-z][a-z0-9_]*")) {
        return false;
      }
    }

    return true;
  }
}
