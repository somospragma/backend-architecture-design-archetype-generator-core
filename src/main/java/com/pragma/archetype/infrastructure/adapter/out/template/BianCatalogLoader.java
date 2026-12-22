package com.pragma.archetype.infrastructure.adapter.out.template;

import static com.pragma.archetype.infrastructure.adapter.out.template.TemplateYaml.entries;
import static com.pragma.archetype.infrastructure.adapter.out.template.TemplateYaml.text;
import static com.pragma.archetype.infrastructure.adapter.out.template.TemplateYaml.texts;

import java.util.Map;

import com.pragma.archetype.domain.model.bian.BianAggregate;
import com.pragma.archetype.domain.model.bian.BianCatalog;
import com.pragma.archetype.domain.model.bian.BianOperation;
import com.pragma.archetype.domain.model.bian.ServiceDomain;
import com.pragma.archetype.domain.model.bian.ServiceDomainSummary;
import com.pragma.archetype.domain.port.out.TemplateRepository.TemplateNotFoundException;

/**
 * Loads the BIAN catalog of the template repository:
 * {@code standards/bian/catalog/index.yml} lists the service domains and
 * {@code service-domains/<name>.yml} has the aggregates and operations of each.
 */
public class BianCatalogLoader {

  static final String CATALOG = "standards/bian/catalog/";

  private final TemplateContentProvider contentProvider;

  public BianCatalogLoader(TemplateContentProvider contentProvider) {
    this.contentProvider = contentProvider;
  }

  /**
   * The index of the catalog.
   *
   * @throws TemplateNotFoundException if the templates have none, or it is invalid
   */
  public BianCatalog load() {
    String path = CATALOG + "index.yml";
    if (!contentProvider.templateExists(path)) {
      throw new TemplateNotFoundException("These templates have no BIAN catalog: use templates v1.0.12 or later "
          + "('templates.version' in .cleanarch.yml, or remove it to use the latest)");
    }
    return TemplateYaml.read(contentProvider, path, data -> new BianCatalog(text(data, "version"),
        entries(data, "serviceDomains").stream()
            .map(entry -> new ServiceDomainSummary(text(entry, "name"), text(entry, "title"),
                text(entry, "description"), texts(entry, "aggregates")))
            .toList()));
  }

  /**
   * A service domain of the catalog.
   *
   * @throws TemplateNotFoundException if its file is missing or invalid
   */
  public ServiceDomain load(ServiceDomainSummary summary) {
    return TemplateYaml.read(contentProvider, CATALOG + "service-domains/" + summary.name() + ".yml",
        data -> new ServiceDomain(text(data, "name"), text(data, "title"), text(data, "description"),
            entries(data, "aggregates").stream().map(BianCatalogLoader::aggregate).toList()));
  }

  private static BianAggregate aggregate(Map<?, ?> entry) {
    String type = text(entry, "type");
    return new BianAggregate(text(entry, "name"), text(entry, "officialName"),
        type == null ? null : BianAggregate.Type.valueOf(type),
        entries(entry, "operations").stream()
            .map(operation -> new BianOperation(text(operation, "name"), text(operation, "method"),
                text(operation, "path"), text(operation, "summary"), texts(operation, "iso20022Types")))
            .toList());
  }
}
