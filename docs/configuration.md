# Configuration Guide

The Clean Architecture Generator is configured through the `.cleanarch.yml` file in your project root.

## Configuration File Structure

```yaml
# Project configuration
name: my-service
basePackage: com.example.myservice
architecture: hexagonal-single
paradigm: reactive
framework: spring
pluginVersion: 1.3.0
createdAt: 2024-01-15T10:30:00
adaptersAsModules: false

# Template configuration
templates:
  mode: production  # or developer
  repository: https://github.com/somospragma/backend-architecture-design-archetype-generator-templates
  version: v1.2.0  # optional: pin a templates release; default is the latest v<plugin major>.x.y
  branch: null     # optional: read a branch instead (e.g. main to try templates not tagged yet)
  localPath: null  # Set path for developer mode
  cache: true

# Domain model: written by generateEntity (DDD)
domain:
  contexts:
    - name: catalog
      aggregates:
        - name: Product
          idType: String
          fields: [name:String, price:BigDecimal]

# Optional standards: written by initCleanArch --standards and addStandard
standards:
  iso20022:        # a name listed by listStandards
    enabled: true
  bian:            # written by initCleanArch --serviceDomain and addServiceDomain
    version: "14.0"
    serviceDomains:
      - name: PaymentOrderInitiation
        aggregates:
          - name: OrderInitiation
            operations: [Exchange]

# Dependency overrides (optional)
dependencyOverrides:
  spring-boot: 3.2.0
  lombok: 1.18.30
```

## Configuration Fields

### Project Configuration

- **name**: Project name (required)
- **basePackage**: Base Java package for the project (required)
- **architecture**: Architecture type (required)
  - `hexagonal-single`: Single-module hexagonal architecture
  - `hexagonal-multi`: Multi-module hexagonal architecture
  - `hexagonal-multi-granular`: Granular multi-module hexagonal architecture
  - `onion-single`: Single-module onion architecture
- **paradigm**: Programming paradigm (required)
  - `imperative`: Traditional imperative programming
  - `reactive`: Reactive programming with Project Reactor
- **framework**: Framework to use (required)
  - `spring`: Spring Boot
  - `quarkus`: Quarkus
- **pluginVersion**: Version of the plugin used
- **createdAt**: Project creation timestamp
- **adaptersAsModules**: Whether adapters should be separate modules (for multi-module architectures)

### Domain Configuration

- **domain.contexts**: bounded contexts of the service and their aggregates. `generateEntity` adds them; adapters and the DDD tasks read them to find each aggregate's package (`<basePackage>.domain.model.<context>.<aggregate>`). Projects created before plugin 1.2.0 have no `domain` section and keep their entities in `domain.model`.

### Standards Configuration

- **standards**: optional standards of the project, by name. Only names that `listStandards` shows are valid. You can declare them before `initCleanArch`, which reads this section and adds them to the ones in `--standards`. In an existing project use `addStandard`: editing this section alone generates nothing.
- **standards.\<name\>.enabled**: `false` leaves the standard out. Default: `true`. The other settings of a standard are kept as you write them.
- **standards.bian**: BIAN service domains the project implements, with their aggregates and operations. You can also write it before `initCleanArch`, which checks it against the catalog and completes what you leave out: without `aggregates` it takes the control record, and without `operations`, all of them.

### Template Configuration

- **mode**: Template loading mode
  - `production`: Download templates from remote repository (default)
  - `developer`: Use local templates for development
- **repository**: GitHub repository URL for templates
- **version**: Templates release tag to use, such as `v1.2.0`. By default the plugin reads the latest release of its major (plugin 1.x reads the newest `v1.x.y` tag), so new templates reach you without updating the plugin. Pin it to keep a project on a fixed release.
- **branch**: Branch to read instead of a release, such as `main` to try templates that are not tagged yet. `version` wins when both are set.
- **localPath**: Path to local templates (for developer mode)
- **cache**: Whether to cache downloaded templates (default: `true`)

### Dependency Overrides

You can override specific dependency versions:

```yaml
dependencyOverrides:
  spring-boot: 3.2.0
  lombok: 1.18.30
  mapstruct: 1.5.5.Final
```

## Developer Mode

For template development, use developer mode:

```yaml
templates:
  mode: developer
  localPath: ../backend-architecture-design-archetype-generator-templates
  cache: false  # Disable caching for hot reload
```

This allows you to:
- Modify templates locally
- See changes immediately without re-downloading
- Test template changes before committing

## Validation

The plugin validates your configuration on every command (except `initCleanArch`). If validation fails, you'll see clear error messages with suggestions for fixing the issues.

Common validation errors:
- Missing required fields
- Invalid package names
- Invalid architecture type
- Malformed YAML syntax

## See Also

- [Commands Reference](commands.md)
- [Architecture Guide](architectures.md)
- [Contributing Guide](../CONTRIBUTING.md)
