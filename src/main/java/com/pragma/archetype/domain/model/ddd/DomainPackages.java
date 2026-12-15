package com.pragma.archetype.domain.model.ddd;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Where DDD building blocks live inside the model package:
 * {@code <model>.<context>.<aggregate>} for aggregates, their events and value
 * objects, and {@code <model>.shared} for the shared kernel.
 */
public final class DomainPackages {

  /** Package of the shared kernel (AggregateRoot, DomainEvent, DomainException). */
  public static final String SHARED = "shared";

  private static final Pattern CONTEXT_NAME = Pattern.compile("[a-z][a-z0-9]*");
  private static final Pattern SERVICE_SUFFIX = Pattern.compile("[-_.]?(service|svc|ms|api)$");

  private DomainPackages() {
  }

  public static String sharedPackage(String modelPackage) {
    return modelPackage + "." + SHARED;
  }

  public static String contextPackage(String modelPackage, String context) {
    return modelPackage + "." + context;
  }

  public static String aggregatePackage(String modelPackage, String context, String aggregate) {
    return contextPackage(modelPackage, context) + "." + aggregate.toLowerCase(Locale.ROOT);
  }

  /** A context name is one lowercase package segment and cannot be the shared kernel. */
  public static boolean isValidContextName(String context) {
    return context != null && CONTEXT_NAME.matcher(context).matches() && !SHARED.equals(context);
  }

  /**
   * Context used when none is given: the project name without a service
   * suffix, as one package segment ("payments-service" → "payments").
   */
  public static String defaultContext(String projectName) {
    String name = projectName == null ? "" : projectName.toLowerCase(Locale.ROOT);
    name = SERVICE_SUFFIX.matcher(name).replaceFirst("");
    name = name.replaceAll("[^a-z0-9]", "");
    return isValidContextName(name) ? name : "core";
  }
}
