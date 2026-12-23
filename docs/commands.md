# Commands Reference

This document provides detailed information about all available Gradle tasks provided by the Clean Architecture Generator plugin.

## initCleanArch

Initializes a new clean architecture project. Gradle tasks do not ask questions: every choice is an option, and an invalid value fails listing the valid ones.

**Usage:**
```bash
./gradlew initCleanArch --package=com.example.payments --architecture=hexagonal-single --paradigm=reactive
```

| Option | Required | Description |
|---|---|---|
| `--package` | yes | Base Java package |
| `--architecture` | no | `hexagonal-single` (default), `hexagonal-multi`, `hexagonal-multi-granular` or `onion-single` |
| `--paradigm` | no | `reactive` (default) or `imperative` |
| `--framework` | no | `spring` (default) |
| `--standards` | no | Optional standards, comma separated. See [listStandards](#liststandards) |
| `--serviceDomain` | no | BIAN service domain the project implements. See [BIAN](#bian) |
| `--aggregates` | no | Aggregates of the service domain, comma separated. Default: its control record |
| `--operations` | no | Operations, comma separated: `Aggregate.Operation`, or just `Operation` with one aggregate. Default: all of each aggregate |

The project name is the one in `settings.gradle.kts`. The task writes the project files and `.cleanarch.yml`.

### BIAN

```bash
./gradlew initCleanArch --package=com.example.payments \
  --serviceDomain=PaymentOrderInitiation \
  --aggregates=PaymentOrderInitiationTransaction,OrderInitiation \
  --operations=OrderInitiation.Exchange
```

This project implements every operation of the control record and only `Exchange` of `OrderInitiation`. If an aggregate is shared by several microservices, each one declares its own operations.

- Everything is checked against the BIAN v14 catalog. A wrong name fails with the valid ones, before writing any file.
- With `--operations` and no `--aggregates`, the aggregates are the ones the operations name.
- A service domain without a control record needs `--aggregates`. One that publishes no operations cannot be used.
- To start with more than one service domain, declare them in [`standards.bian`](configuration.md#standards-configuration) before the init. One per microservice is recommended.

The init declares the choice in `.cleanarch.yml`; it does not generate the aggregates, because their fields are yours. `generateEntity --name=PaymentOrderInitiationTransaction --fields=...` places each one in the context of its service domain (`domain.model.paymentorderinitiation`). The official REST routes are the next [phase step](design/ddd-bian-iso20022.md#fases).

## listStandards

Lists the optional standards the templates provide, such as ISO 20022, and marks the ones the project uses. It works before `initCleanArch`.

```bash
./gradlew listStandards
```

DDD is not in the list: every project has it. The standards come from the templates, so a new one needs a new templates release, not a plugin release. 
| Standard | What it adds |
|---|---|
| `iso20022` | Value objects (`Money`, `Iban`, `Bic`...) and mappers for `pain.001` and `pacs.008`. See the [guide](iso20022.md) |

BIAN is not in the list either, because it needs a service domain: choose it with [`initCleanArch --serviceDomain`](#bian) or [`addServiceDomain`](#addservicedomain).

## listServiceDomains

Searches the BIAN v14 service domains, to know which one your microservice implements. It works before `initCleanArch`.

```bash
./gradlew listServiceDomains --search=payment
```

| Option | Required | Description |
|---|---|---|
| `--search` | no | Words to look for in the name, the description and the aggregates. All of them must match. BIAN is in English. Without it, the 258 service domains are listed |

The ones that match by name come first. The catalog comes with the templates (`v1.0.12` or later), so the plugin never calls BIAN.

## showServiceDomain

Shows a service domain: its aggregates, the operations of each one with their official routes, and the ISO 20022 types it uses.

```bash
./gradlew showServiceDomain --name=PaymentOrderInitiation
```

| Option | Required | Description |
|---|---|---|
| `--name` | yes | Service domain, ignoring case and spaces. An unknown name fails with the closest ones |

`CR` is the control record, the main aggregate; `BQ` are the behavior qualifiers, the additional ones. An aggregate whose BIAN name is not valid in Java shows both names. BIAN publishes no operations for 16 service domains, and no control record for three (`FiduciaryAgreement`, `InteractiveHelp` and `PartyAssetDirectory`); the command says so.

## addStandard

Adds a standard to a project that already exists: its files, its dependencies and its entry in `.cleanarch.yml`.

```bash
./gradlew addStandard --name=<standard>
```

It never overwrites: if one of the files already exists, it fails and changes nothing.

In a project created with a plugin older than 1.3.0, run `./gradlew validateStructure` afterwards: it regenerates the architecture tests, and the old ones do not let adapters use a standard.

## addServiceDomain

Adds a BIAN service domain to a project that already exists, or more aggregates and operations of one it has. It only updates `.cleanarch.yml`, and keeps what was declared.

```bash
./gradlew addServiceDomain --name=PaymentOrderInitiation --aggregates=Compliance
```

| Option | Required | Description |
|---|---|---|
| `--name` | yes | Service domain |
| `--aggregates`, `--operations` | no | As in [`initCleanArch`](#bian) |

## generateEntity

Generates an **aggregate root** (DDD) and its creation event in a bounded context, and declares it in `.cleanarch.yml`.

**Usage:**
```bash
./gradlew generateEntity --name=Product --fields=name:String,price:BigDecimal --context=catalog
```

| Option | Required | Description |
|---|---|---|
| `--name` | yes | Aggregate root class, PascalCase |
| `--fields` | yes | Fields of the root: `name:Type,other:Type` (the id is added for you) |
| `--context` | no | Bounded context, one lowercase word. Default: the BIAN service domain that has the aggregate, the only declared context, or the project name without a service suffix (`payments-service` → `payments`) |
| `--idType` | no | `String` (default, a UUID string), `UUID` or `Long` (given to `create`) |

**Generated files** (package `<base>.domain.model`):
- `<context>/<aggregate>/Product.java`: the root. Behaviour methods, getters, no setters; `create(...)` raises `ProductCreated`; the public constructor rebuilds an existing one.
- `<context>/<aggregate>/ProductCreated.java`: the creation event (a record).
- `shared/AggregateRoot.java`, `shared/DomainEvent.java`, `shared/DomainException.java`: the shared kernel, the first time.

Driven adapters generated with `--entity=Product` import the aggregate from its package.

## generateValueObject

Generates a value object: an immutable record that validates its values in the constructor.

```bash
./gradlew generateValueObject --name=Money --fields=amount:BigDecimal,currency:String --aggregate=Product
```

- `--aggregate`: puts it in the aggregate's package.
- `--context`: puts it in the context's package, shared by its aggregates.
- With neither, it uses the only declared aggregate; with several, the task fails and lists them.

## generateDomainEvent

Generates a domain event: a record implementing `DomainEvent`, with its `occurredOn` instant. Name it in past tense.

```bash
./gradlew generateDomainEvent --name=ProductPriceChanged --fields=productId:String,price:BigDecimal --aggregate=Product
```

`--fields` is optional; `--aggregate` and `--context` work as in `generateValueObject`.

The generated projects include `DddRulesTest` (ArchUnit): bounded contexts and aggregates do not depend on each other, aggregates have no public setters, and value objects and events are immutable. See [the design](design/ddd-bian-iso20022.md).

## generateOutputAdapter

Generates a driven adapter (output adapter) for external dependencies.

**Usage:**
```bash
./gradlew generateOutputAdapter
```

**Interactive Prompts:**
- Adapter type (MongoDB, PostgreSQL, REST Client, etc.)
- Adapter name
- Entity name
- Package name (optional, auto-generated if not provided)

**Generated Files:**
- Adapter implementation class
- Port interface (if not exists)
- Entity/Model classes
- Configuration classes (if needed)
- Test files
- Updated `build.gradle` with dependencies
- Updated `application.yml` with configuration

**Example:**
```bash
$ ./gradlew generateOutputAdapter
Select adapter type:
1. MongoDB
2. PostgreSQL
3. REST Client
4. Redis
Enter choice: 1

Enter adapter name: UserPersistence
Enter entity name: User

✓ Adapter generated successfully!
  - UserPersistenceAdapter.java
  - UserRepository.java
  - MongoConfig.java
  - application.yml updated
  - build.gradle updated
```

## generateInputAdapter

Generates an entry point: `rest`, `graphql`, `grpc`, `sqs-consumer` or `scheduled`.

```bash
./gradlew generateInputAdapter --name=Order --type=rest --useCase=PlaceOrder \
  --endpoints="/orders:POST:execute:Order:order:BODY:Order|/orders/{id}:GET:findById:Order:id:PATH:UUID"
```

| Option | Required | What it is |
|---|---|---|
| `--name` | Yes | Name of the adapter |
| `--type` | No | Adapter type, `rest` by default |
| `--useCase` | No | Use case it injects, without the `UseCase` suffix |
| `--endpoints` | For `rest` | `/path:METHOD:useCaseMethod:Return[:param:SOURCE:Type...]`, separated by `\|`. `SOURCE` is `PATH`, `QUERY` or `BODY` |

With templates that know the routes (1.4.0+), a `rest` adapter has exactly these endpoints:

- The path is the one you write, without a prefix.
- Domain types are not exposed: `Order` as a body becomes the record `OrderRequest`, and as a return type `OrderResponse`. Their fields are yours to add.
- A path variable you do not declare is a `String`. Path and query parameters hold one value (`UUID`, `int`, `BigDecimal`, `LocalDate`...); any other type is read as `String`.
- An invalid value answers 400. Each endpoint answers 501 until you implement it.
- Two endpoints that call the same use case method are told apart by verb: `postExecute`, `putExecute`.

## generateUseCase

Generates a use case and, in hexagonal architectures, its input port.

```bash
./gradlew generateUseCase --name=PlaceOrder \
  --methods="execute:Order:order:Order|findById:Optional<Order>:id:UUID|findAll:List<Order>"
```

| Option | Required | What it is |
|---|---|---|
| `--name` | Yes | Name, without the `UseCase` suffix |
| `--methods` | Yes | `method:Return[:param:Type...]`, methods separated by `\|` |
| `--packageName` | No | Package; by default the one of the architecture |

- Aggregates and value objects of the domain model are found and imported. If two contexts have the same type, write it with its package.
- A type the project does not have is generated as `Object`, with a warning. Create it first with `generateEntity` or `generateValueObject`.
- In reactive projects `Order` returns `Mono<Order>`, `List<Order>` returns `Flux<Order>` and `void` returns `Mono<Void>`.
- Each method fails with `UnsupportedOperationException` until you implement it.

## validateTemplates

Validates all templates for syntax errors and missing variables.

**Usage:**
```bash
./gradlew validateTemplates
```

**Options:**
- Validate all templates (default)
- Validate specific architecture
- Validate specific adapter

**Example:**
```bash
$ ./gradlew validateTemplates
Validating templates...
✓ Architecture templates: 4 valid
✓ Adapter templates: 12 valid
✓ All templates validated successfully!
```

## Common Options

All commands support these Gradle options:

- `--info`: Show detailed logging
- `--debug`: Show debug logging
- `--stacktrace`: Show full stack traces on errors
- `--scan`: Generate a build scan

**Example:**
```bash
./gradlew generateOutputAdapter --info
```

## Error Handling

If a command fails, the plugin will:
1. Display clear error messages
2. Provide suggestions for fixing the issue
3. Rollback any partial changes (for generation commands)
4. Show the backup location if rollback fails

## See Also

- [Getting Started Guide](getting-started.md)
- [Configuration Guide](configuration.md)
- [Architecture Guide](architectures.md)
