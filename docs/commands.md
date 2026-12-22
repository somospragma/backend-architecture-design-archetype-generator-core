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

The project name is the one in `settings.gradle.kts`. The task writes the project files and `.cleanarch.yml`.

## listStandards

Lists the optional standards the templates provide, such as ISO 20022, and marks the ones the project uses. It works before `initCleanArch`.

```bash
./gradlew listStandards
```

DDD is not in the list: every project has it. The standards come from the templates, so a new one needs a new templates release, not a plugin release. 
| Standard | What it adds |
|---|---|
| `iso20022` | Value objects (`Money`, `Iban`, `Bic`...) and mappers for `pain.001` and `pacs.008`. See the [guide](iso20022.md) |

BIAN is next; see the [phases of the design](design/ddd-bian-iso20022.md#fases).

## addStandard

Adds a standard to a project that already exists: its files, its dependencies and its entry in `.cleanarch.yml`.

```bash
./gradlew addStandard --name=<standard>
```

It never overwrites: if one of the files already exists, it fails and changes nothing.

In a project created with a plugin older than 1.3.0, run `./gradlew validateStructure` afterwards: it regenerates the architecture tests, and the old ones do not let adapters use a standard.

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
| `--context` | no | Bounded context, one lowercase word. Default: the context of the only declared one, or the project name without a service suffix (`payments-service` → `payments`) |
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

Generates a driving adapter (input adapter) for external interfaces.

**Usage:**
```bash
./gradlew generateInputAdapter
```

**Interactive Prompts:**
- Adapter type (REST Controller, GraphQL, gRPC, etc.)
- Adapter name
- Operations/endpoints

**Generated Files:**
- Controller/Handler class
- Request/Response DTOs
- Mapper classes
- Configuration classes (if needed)
- Test files
- Updated `build.gradle` with dependencies

**Example:**
```bash
$ ./gradlew generateInputAdapter
Select adapter type:
1. REST Controller
2. GraphQL
3. gRPC
Enter choice: 1

Enter controller name: UserController
Enter operations (comma-separated): create,findById,update,delete

✓ Adapter generated successfully!
  - UserController.java
  - UserRequest.java
  - UserResponse.java
  - UserMapper.java
```

## generateUseCase

Generates a use case (application service) with its port interfaces.

**Usage:**
```bash
./gradlew generateUseCase
```

**Interactive Prompts:**
- Use case name
- Input/output types
- Required ports

**Generated Files:**
- Use case implementation class
- Input port interface
- Output port interfaces (if needed)
- Test files

**Example:**
```bash
$ ./gradlew generateUseCase
Enter use case name: CreateUser
Enter input type: CreateUserCommand
Enter output type: User

✓ Use case generated successfully!
  - CreateUserUseCase.java
  - CreateUserPort.java
  - CreateUserUseCaseTest.java
```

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
