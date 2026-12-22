package com.pragma.archetype.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.yaml.snakeyaml.Yaml;

import com.pragma.archetype.domain.model.bian.BianAggregate;
import com.pragma.archetype.domain.model.bian.BianAggregate.Type;
import com.pragma.archetype.domain.model.bian.BianCatalog;
import com.pragma.archetype.domain.model.bian.BianOperation;
import com.pragma.archetype.domain.model.bian.ServiceDomain;
import com.pragma.archetype.domain.model.bian.ServiceDomainSummary;
import com.pragma.archetype.domain.model.config.ProjectConfig;
import com.pragma.archetype.domain.model.ddd.AggregateDefinition;
import com.pragma.archetype.domain.model.project.ArchitectureType;
import com.pragma.archetype.domain.model.project.Framework;
import com.pragma.archetype.domain.model.project.Paradigm;
import com.pragma.archetype.domain.port.out.TemplateRepository;

class ServiceDomainSelectorTest {

  private static final List<ServiceDomain> DOMAINS = List.of(
      new ServiceDomain("Payment", null, null, List.of(
          aggregate("Transaction", null, Type.CR, "Initiate", "Update", "Retrieve"),
          aggregate("Compliance", null, Type.BQ, "Retrieve"),
          aggregate("SpinOff", "Spin-Off", Type.BQ, "Exchange", "Execute"))),
      new ServiceDomain("HelpDesk", null, null, List.of(aggregate("Help", null, Type.BQ, "Notify"))),
      new ServiceDomain("OperationsLog", null, null, List.of()));

  private final TemplateRepository templates = mock(TemplateRepository.class);
  private final ServiceDomainSelector selector = new ServiceDomainSelector(templates);
  private final ProjectConfig project = ProjectConfig.builder().name("orders-service").basePackage("com.acme")
      .architecture(ArchitectureType.HEXAGONAL_SINGLE).paradigm(Paradigm.REACTIVE).framework(Framework.SPRING).build();

  @BeforeEach
  void setUp() {
    when(templates.loadBianCatalog()).thenReturn(new BianCatalog("14.0", DOMAINS.stream()
        .map(domain -> new ServiceDomainSummary(domain.name(), null, null, List.of())).toList()));
    when(templates.loadServiceDomain(any())).thenAnswer(call -> DOMAINS.stream()
        .filter(domain -> domain.name().equals(call.<ServiceDomainSummary>getArgument(0).name())).findFirst()
        .orElseThrow());
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', nullValues = "-", value = {
      "-                      | -                               | Transaction[Initiate, Update, Retrieve]",
      "-                      | retrieve,Initiate               | Transaction[Initiate, Retrieve]",
      "Compliance             | -                               | Compliance[Retrieve]",
      "spin-off               | execute                         | SpinOff[Execute]",
      "SpinOff,Transaction    | Transaction.Update              | Transaction[Update] SpinOff[Exchange, Execute]",
      "-                      | SpinOff.Exchange,Compliance.Retrieve | Compliance[Retrieve] SpinOff[Exchange]" })
  void choosesAggregatesAndOperations(String aggregates, String operations, String expected) {
    ProjectConfig config = selector.declare(project, "payment", list(aggregates), list(operations));
    assertThat(chosen(config)).isEqualTo("Payment: " + expected);
    assertThat(config.bian().orElseThrow().version()).isEqualTo("14.0");
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', nullValues = "-", value = {
      "Paymant       | -          | -                   | Did you mean Payment?",
      "OperationsLog | -          | -                   | publishes no operations",
      "HelpDesk      | -          | -                   | no control record, so choose its aggregates. Valid values: Help",
      "Payment       | Refund     | -                   | no aggregate 'Refund'. Valid values: Transaction, Compliance, SpinOff",
      "Payment       | Compliance | Update              | no operation 'Update'. Valid values: Retrieve",
      "Payment       | Compliance | Transaction.Update  | Add Transaction to the aggregates",
      "Payment       | -          | Compliance.Retrieve,Update | <Aggregate>.Update",
      "''            | Compliance | -                   | --serviceDomain=<name>" })
  void rejectsWhatIsNotInTheCatalog(String name, String aggregates, String operations, String message) {
    List<String> chosenAggregates = list(aggregates);
    List<String> chosenOperations = list(operations);
    assertThatThrownBy(() -> selector.declare(project, name, chosenAggregates, chosenOperations))
        .isInstanceOf(IllegalArgumentException.class).hasMessageContaining(message);
  }

  @Test
  void aProjectWithoutBianStaysTheSame() {
    assertThat(selector.declare(project, "", List.of(), List.of())).isSameAs(project);
  }

  @Test
  void addingMergesWithWhatIsDeclared() {
    ProjectConfig config = selector.declare(project, "Payment", List.of(), List.of("Initiate"));
    config = selector.declare(config, "Payment", List.of("Transaction", "Compliance"), List.of("Transaction.Update"));
    config = selector.declare(config, "HelpDesk", List.of("Help"), List.of());
    assertThat(chosen(config)).isEqualTo("Payment: Transaction[Initiate, Update] Compliance[Retrieve]; HelpDesk: Help[Notify]");
  }

  @Test
  void completesWhatTheConfigurationDeclares() {
    ProjectConfig config = declared("{version: '14.0', team: core, serviceDomains: [{name: Payment},"
        + " {name: HelpDesk, aggregates: [{name: Help}]}]}");
    ProjectConfig completed = selector.declare(config, "", List.of(), List.of());
    assertThat(chosen(completed))
        .isEqualTo("Payment: Transaction[Initiate, Update, Retrieve]; HelpDesk: Help[Notify]");
    assertThat(completed.standards().get("bian")).containsEntry("team", "core").doesNotContainKey("enabled");
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', value = {
      "{enabled: true}                                 | BIAN needs a service domain",
      "{version: 13, serviceDomains: [{name: Payment}]} | BIAN 13 is not available: the catalog is 14.0",
      "{serviceDomains: Payment}                       | 'serviceDomains' in standards.bian must be a list",
      "{serviceDomains: [Payment]}                     | needs a 'name'",
      "{serviceDomains: [{name: Payment, aggregates: [{name: Refund}]}]} | no aggregate 'Refund'" })
  void rejectsAnInvalidDeclaration(String settings, String message) {
    ProjectConfig config = declared(settings);
    assertThatThrownBy(() -> selector.declare(config, "", List.of(), List.of()))
        .isInstanceOf(IllegalArgumentException.class).hasMessageContaining(message);
  }

  @Test
  void bianNamesTheContextAndAddsNoFiles() {
    ProjectConfig config = selector.declare(project, "Payment", List.of(), List.of());
    assertThat(config.activeStandards()).containsExactly("bian");
    assertThat(config.activeStandardsWithFiles()).isEmpty();
    assertThat(config.defaultContextFor("Transaction")).isEqualTo("payment");
    assertThat(config.defaultContextFor("Other")).isEqualTo("payment");

    ProjectConfig two = selector.declare(config, "HelpDesk", List.of("Help"), List.of());
    assertThat(two.defaultContextFor("Help")).isEqualTo("helpdesk");
    assertThat(two.defaultContextFor("Other")).isEqualTo("orders");

    ProjectConfig withContext = config.withAggregate("sales", new AggregateDefinition("Sale", "String", List.of()));
    assertThat(withContext.defaultContextFor("Sale")).isEqualTo("sales");
    assertThat(withContext.defaultContextFor("Transaction")).isEqualTo("payment");
    assertThat(withContext.defaultContextFor("Other")).isEqualTo("sales");
  }

  private ProjectConfig declared(String settings) {
    Map<String, Object> bian = new Yaml().load(settings);
    return project.toBuilder().standards(Map.of("bian", bian)).build();
  }

  private static String chosen(ProjectConfig config) {
    return String.join("; ", config.bian().orElseThrow().serviceDomains().stream()
        .map(domain -> domain.name() + ": " + String.join(" ", domain.aggregates().stream()
            .map(aggregate -> aggregate.name() + aggregate.operations()).toList()))
        .toList());
  }

  private static List<String> list(String values) {
    return values == null ? List.of() : Stream.of(values.split(",")).map(String::trim).toList();
  }

  private static BianAggregate aggregate(String name, String official, Type type, String... operations) {
    return new BianAggregate(name, official, type, Arrays.stream(operations)
        .map(operation -> new BianOperation(operation, "PUT", "/x", null, List.of())).toList());
  }
}
