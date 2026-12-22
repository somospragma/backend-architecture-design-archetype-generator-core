package com.pragma.archetype.infrastructure.adapter.in.gradle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.gradle.api.GradleException;
import org.gradle.api.Project;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.pragma.archetype.domain.model.bian.BianCatalog;
import com.pragma.archetype.domain.model.bian.BianSelection;
import com.pragma.archetype.domain.port.out.TemplateRepository.TemplateNotFoundException;
import com.pragma.archetype.infrastructure.adapter.out.config.YamlConfigurationAdapter;
import com.pragma.archetype.infrastructure.adapter.out.template.FreemarkerTemplateRepository;

class BianCatalogTasksTest {

  private static final String INDEX = """
      version: '14.0'
      serviceDomains:
      - {name: Payment, title: Payment, description: Pays an order, aggregates: [PaymentLog, SpinOff]}
      - {name: HelpDesk, title: Help Desk, description: '%s', aggregates: [Help]}
      - {name: OperationsLog, title: Operations Log, description: Logs, aggregates: []}
      """.formatted("word ".repeat(40).trim());

  @TempDir
  Path folder;
  private Path catalog;
  private Path projectDir;

  @BeforeEach
  void setUp() throws IOException {
    Path templates = folder.resolve("templates");
    catalog = templates.resolve("standards/bian/catalog");
    Files.createDirectories(catalog.resolve("service-domains"));
    write("index.yml", INDEX);
    write("service-domains/Payment.yml", """
        name: Payment
        description: Pays an order
        aggregates:
        - name: PaymentLog
          type: CR
          operations:
          - {name: Initiate, method: POST, path: /Payment/Initiate, summary: Start it, iso20022Types: [Payment, Amount]}
        - name: SpinOff
          officialName: Spin-Off
          type: BQ
          operations:
          - {name: Update, method: PUT, path: '/Payment/{paymentid}/Spin-Off/{spinoffid}/Update'}
        """);
    write("service-domains/HelpDesk.yml", """
        name: HelpDesk
        aggregates:
        - {name: Help, type: BQ, operations: [{name: Notify, method: GET, path: /HelpDesk/Notify}]}
        """);
    write("service-domains/OperationsLog.yml", "{name: OperationsLog, aggregates: []}");
    projectDir = Files.createDirectory(folder.resolve("project"));
    Files.writeString(projectDir.resolve(".cleanarch.yml"), "templates:\n  mode: developer\n  localPath: '" + templates + "'\n");
  }

  @Test
  void listsEveryServiceDomain() {
    List<String> lines = BianCatalogText.list(repository().loadBianCatalog(), "");
    assertThat(lines).startsWith("BIAN 14.0 service domains (3):", "  • Payment - Pays an order")
        .contains("  • OperationsLog - (BIAN publishes no operations) Logs");
    assertThat(lines.get(2)).startsWith("  • HelpDesk - word").endsWith("word...").hasSizeLessThan(130);
  }

  @Test
  void listsTheOnesThatMatch() {
    BianCatalog bian = repository().loadBianCatalog();
    assertThat(BianCatalogText.list(bian, " spinoff "))
        .startsWith("BIAN 14.0 service domains that match 'spinoff' (1):", "  • Payment - Pays an order");
    assertThat(BianCatalogText.list(bian, "pago"))
        .containsExactly("No BIAN service domain matches 'pago'. Names and descriptions are in English.");
  }

  @Test
  void showsAggregatesOperationsAndRoutes() {
    assertThat(show("payment")).containsExactly(
        "Payment (BIAN 14.0)",
        "Pays an order",
        "",
        "Aggregates (CR: control record, the main one; BQ: behavior qualifier):",
        "  CR PaymentLog",
        "     - Initiate: Start it",
        "       POST /Payment/Initiate",
        "  BQ SpinOff (in BIAN: Spin-Off)",
        "     - Update",
        "       PUT /Payment/{paymentid}/Spin-Off/{spinoffid}/Update",
        "",
        "ISO 20022 types it uses: Amount, Payment");
  }

  @Test
  void saysWhatTheSpecificationDoesNotPublish() {
    assertThat(show("HelpDesk")).anyMatch(line -> line.contains("no control record"));
    assertThat(show("OperationsLog")).last().asString().contains("no operations");
  }

  @Test
  void theTasksRunBeforeTheProjectExists() {
    ListServiceDomainsTask list = project().getTasks().create("list", ListServiceDomainsTask.class);
    list.setSearch("payment");
    assertThat(list.getSearch()).isEqualTo("payment");
    assertThatCode(list::listServiceDomains).doesNotThrowAnyException();

    ShowServiceDomainTask show = showTask("Help Desk");
    assertThat(show.getServiceDomain()).isEqualTo("Help Desk");
    assertThatCode(show::showServiceDomain).doesNotThrowAnyException();
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', value = {
      "''       | --name is required",
      "Paymant  | Did you mean Payment?",
      "Mortgage | listServiceDomains --search" })
  void anUnknownNameSaysWhatToDo(String name, String message) {
    assertThatThrownBy(showTask(name)::showServiceDomain).isInstanceOf(GradleException.class)
        .hasMessageContaining(message);
  }

  @Test
  void addsAServiceDomainToAProject() throws IOException {
    Path file = projectDir.resolve(".cleanarch.yml");
    AddServiceDomainTask task = project().getTasks().create("add", AddServiceDomainTask.class);
    assertThatThrownBy(task::addServiceDomain).hasMessageContaining("--name is required");
    task.setServiceDomain("Payment");
    assertThatThrownBy(task::addServiceDomain).isInstanceOf(GradleException.class)
        .hasMessageContaining("not initialized");

    initialize();
    task.setAggregates("PaymentLog, Spin-Off");
    task.setOperations("SpinOff.Update");
    task.addServiceDomain();

    BianSelection selection = new YamlConfigurationAdapter().readConfiguration(projectDir).orElseThrow().bian()
        .orElseThrow();
    assertThat(BianCatalogText.selection(selection)).startsWith("BIAN 14.0:", "  Payment",
        "    - PaymentLog: Initiate", "    - SpinOff: Update");
    assertThat(Files.readString(file)).contains("localPath").doesNotContain("&id");

    task.setOperations("SpinOff.Nope");
    assertThatThrownBy(task::addServiceDomain).hasMessageContaining("Valid values: Update");
    assertThat(new YamlConfigurationAdapter().readConfiguration(projectDir).orElseThrow().bian()).contains(selection);
  }

  @Test
  void addStandardSendsBianToItsOwnCommand() throws IOException {
    initialize();
    AddStandardTask task = project().getTasks().create("addStandard", AddStandardTask.class);
    task.setStandardName("bian");
    assertThatThrownBy(task::addStandard).hasMessageContaining("use addServiceDomain");
  }

  @Test
  void templatesWithoutTheCatalogSayWhichOnesHaveIt() throws IOException {
    Files.delete(catalog.resolve("index.yml"));
    ListServiceDomainsTask list = project().getTasks().create("list", ListServiceDomainsTask.class);
    assertThatThrownBy(list::listServiceDomains).isInstanceOf(GradleException.class).hasMessageContaining("v1.0.12");
    assertThatThrownBy(showTask("Payment")::showServiceDomain).isInstanceOf(GradleException.class)
        .hasMessageContaining("v1.0.12");
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', value = {
      "serviceDomains: [{name: ../out}]                   | Invalid service domain name",
      "serviceDomains: [{name: A, aggregates: B}]         | 'aggregates' must be a list" })
  void rejectsAnInvalidIndex(String index, String message) throws IOException {
    write("index.yml", index);
    FreemarkerTemplateRepository repository = repository();
    assertThatThrownBy(repository::loadBianCatalog).isInstanceOf(TemplateNotFoundException.class)
        .hasMessageContaining(message);
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', value = {
      "{aggregates: []}                                            | needs 'name'",
      "{name: Payment, aggregates: [{name: A}]}                    | needs 'name' and 'type'",
      "{name: Payment, aggregates: [{name: A, type: XX}]}          | XX",
      "{name: Payment, aggregates: [{name: A, type: CR, operations: [{name: B}]}]} | needs 'name', 'method' and 'path'" })
  void rejectsAnInvalidServiceDomain(String content, String message) throws IOException {
    write("service-domains/Payment.yml", content);
    assertThatThrownBy(() -> show("Payment")).isInstanceOf(TemplateNotFoundException.class)
        .hasMessageContaining("Payment.yml").hasMessageContaining(message);
  }

  private void initialize() throws IOException {
    Path file = projectDir.resolve(".cleanarch.yml");
    Files.writeString(file, Files.readString(file) + """
        project: {name: orders, basePackage: com.acme}
        architecture: {type: hexagonal-single, paradigm: reactive, framework: spring}
        """);
  }

  private List<String> show(String name) {
    FreemarkerTemplateRepository repository = repository();
    BianCatalog bian = repository.loadBianCatalog();
    return BianCatalogText.show(bian.version(), repository.loadServiceDomain(bian.find(name).orElseThrow()));
  }

  private FreemarkerTemplateRepository repository() {
    return new FreemarkerTemplateRepository(folder.resolve("templates"));
  }

  private ShowServiceDomainTask showTask(String name) {
    ShowServiceDomainTask task = project().getTasks().create("show", ShowServiceDomainTask.class);
    task.setServiceDomain(name);
    return task;
  }

  private Project project() {
    return ProjectBuilder.builder().withProjectDir(projectDir.toFile()).build();
  }

  private void write(String file, String content) throws IOException {
    Files.writeString(catalog.resolve(file), content);
  }
}
