# Diseño: DDD, BIAN e ISO 20022

Estado: **aprobado** (2026-12-14). Implementación por fases, ver [Fases](#fases).

Este documento recoge las decisiones de arquitectura para que el generador produzca dominios DDD y, de forma opcional, servicios alineados con BIAN e ISO 20022. Las mismas reglas aplican a los arquetipos fijos que se mantienen a mano en otros repositorios.

## Principio general

- **DDD es obligatorio** en todo proyecto generado.
- **BIAN e ISO 20022 son opcionales e independientes:** un proyecto puede usar los dos, uno solo o ninguno.
- **Un solo modelo de dominio:** contexto → agregados → operaciones. BIAN no cambia la estructura; solo define de dónde salen los nombres.

## DDD (siempre)

### Estructura

- Cada microservicio corresponde a un **contexto delimitado** (bounded context). Puede alojar más de uno cuando hay una razón justificada, pero cada contexto queda aislado en su propio paquete.
- El dominio se organiza en paquetes por contexto y, dentro de cada contexto, por agregado. Se usa paquete por agregado aunque haya uno solo, para agregar otros sin reorganizar.

```
domain/model/
  shared/           núcleo compartido: AggregateRoot, DomainEvent, DomainException
  <contexto>/
    <agregado>/     raíz, entidades internas, value objects y eventos
domain/ports/       un puerto de repositorio por agregado: I<Agregado>Gateway
```

### Modelo

- **Agregados:** la raíz concentra el comportamiento y protege sus invariantes. No expone setters públicos ni usa anotaciones de framework (Lombok `@Data`, JPA, Spring). Las entidades internas solo se alcanzan a través de la raíz.
- **Value objects:** inmutables y autovalidados al construirse (`record` de Java).
- **Eventos de dominio y excepciones de dominio** forman parte del modelo.
- **Repositorios:** un puerto de repositorio por agregado (`I<Agregado>Gateway`, en el paquete de puertos), nunca por entidad interna.

### Reglas entre agregados y contextos

- Un agregado referencia a otro solo por su identificador, nunca por la clase.
- Un contexto no depende de otro; se comunican por puertos o eventos de dominio.
- Si el micro usa un agregado que vive en otro micro, solo conoce su identificador y un puerto de salida (por ejemplo, un cliente REST).
- **Un agregado repartido en varios micros:** cada micro declara el agregado con las operaciones que implementa, y solo genera e implementa esas.

### Pruebas de arquitectura

Los proyectos generados incluyen reglas ArchUnit que verifican:

- el dominio no depende de frameworks;
- los agregados solo se referencian por identificador;
- ningún contexto depende de otro;
- los value objects son inmutables.

### Sin BIAN

Los nombres de contextos, agregados y operaciones los define el equipo con el lenguaje ubicuo del negocio. Solo se valida que sean identificadores Java válidos. Las rutas REST siguen una convención simple de recursos, por ejemplo `POST /pagos` y `GET /pagos/{id}`.

## BIAN (opcional)

### Versión y fuente

- **BIAN v14**, la última publicada.
- Fuente oficial: [`bian-official/public`](https://github.com/bian-official/public), carpeta `release14.0.0/apis-iso20022_ext-ddd/oas3/yamls`. Son 258 service domains en OpenAPI, con licencia Apache 2.0. Cada uno se publica como *"BIAN Service Domain (expanded with ISO20022) | DDD Bounded Context"*.

### Correspondencia con DDD

| BIAN | DDD |
|---|---|
| Service domain | Contexto delimitado |
| Control record (CR) | Agregado raíz principal del service domain |
| Behavior qualifier (BQ) | Agregado adicional del service domain |
| Operación de servicio (Initiate, Update, Retrieve, Exchange, Execute, ...) | Caso de uso |

Los nombres del CR y de los BQ salen de la especificación: cada operación del OpenAPI está etiquetada como `CR (DDD Aggregate) - <nombre>` o `BQ (DDD Aggregate) - <nombre>`. Ejemplo, `PaymentOrderInitiation`:

| Agregado | Tipo | Operaciones |
|---|---|---|
| PaymentOrderInitiationTransaction | CR | Initiate, Update, Retrieve |
| Compliance | BQ | Retrieve |
| Confirmation | BQ | Retrieve |
| OrderInitiation | BQ | Exchange, Retrieve |

### Reglas

- Los nombres no se inventan: service domain, CR, BQ y operaciones salen del catálogo oficial v14.
- Por defecto se implementa **solo el control record**. Los behavior qualifiers se agregan cuando el negocio los necesita.
- Las rutas REST son las de la especificación del service domain, por ejemplo `PUT /PaymentOrderInitiation/{paymentorderinitiationid}/OrderInitiation/{orderinitiationid}/Exchange`.
- Se permite más de un service domain por micro, cada uno aislado como contexto independiente. La recomendación es uno por micro.
- La documentación del micro indica qué service domain, qué agregados (CR o BQ) y qué operaciones implementa.

## ISO 20022 (opcional)

- Los mensajes ISO 20022 (`pain`, `pacs`, `camt`, ...) viven solo en infraestructura, como **capa anticorrupción**. El dominio nunca conoce su estructura.
- El dominio usa value objects de negocio con las validaciones del estándar: monto con moneda, moneda ISO 4217, IBAN, BIC.
- Mapeadores en infraestructura traducen entre mensajes ISO 20022 y el modelo de dominio.
- Implementación por etapas: primero con una librería existente y después desde los XSD oficiales. El cambio no toca el dominio.
- Librería: **Prowide ISO 20022**, revisada el 2026-12-22. Licencia Apache 2.0, versión de diciembre de 2026, sin vulnerabilidades conocidas. En contra: pesa unos 57 MB porque trae todos los mensajes.
- Los value objects van directamente en `domain.model.shared`: las reglas de DDD permiten a todo agregado usar ese paquete, pero no uno dentro de él.
- Una cuenta es un IBAN o un número propio del banco, porque Colombia y otros países no usan IBAN.
- Primeros mensajes: `pain.001.001.09` y `pacs.008.001.08`. El detalle está en la [guía](../iso20022.md).
- Con BIAN, los tipos ISO 20022 que referencia la especificación v14 son la base de los value objects.

## En el generador

### Configuración

Todo queda declarado en `.cleanarch.yml`. Con BIAN:

```yaml
standards:
  bian:
    version: "14.0"
    serviceDomains:
      - name: PaymentOrderInitiation
        aggregates:
          - name: PaymentOrderInitiationTransaction
            operations: [Initiate, Update, Retrieve]
          - name: OrderInitiation
            operations: [Exchange]
  iso20022:
    enabled: true
```

Sin BIAN, la misma estructura con nombres propios (contexto, agregados, operaciones).

### Mecanismo de estándares

- Cada estándar vive en templates, en `standards/<nombre>/`, y se ofrece si está en `standards/index.yml`. El plugin no conoce ninguno por su nombre.
- `standard.yml` declara archivos y dependencias por **capa** (`domain`, `infrastructure`, `test`), no por ruta. El plugin los ubica en los módulos de cada arquitectura.
- El dominio no admite dependencias: el plugin rechaza un estándar que las declare.
- La capa anticorrupción va en `<base>.infrastructure.standards`. En `hexagonal-multi-granular` queda en el módulo `infrastructure/helpers`, porque ahí cada adaptador es un módulo y todos deben poder usarla.
- `initCleanArch --standards` y `addStandard` activan un estándar; `listStandards` los muestra. Un nombre desconocido falla con la lista de válidos y sin escribir archivos.

### Catálogo BIAN

- Un script del repositorio de templates descarga los OpenAPI de v14 y genera un catálogo por service domain: nombre, descripción, agregados (CR o BQ), operaciones con su ruta y tipos ISO 20022.
- El catálogo se versiona con los tags de templates. El plugin no consulta a BIAN en tiempo de ejecución.
- Se redistribuye bajo Apache 2.0, citando la fuente.
- Si el nombre de un agregado no es válido en Java (`SecuritySpin-OffAction`), el catálogo guarda uno válido y conserva el oficial. Las rutas no cambian.

### Flujo

Las tareas de Gradle no son interactivas (y deben funcionar en CI), así que el generador no pregunta: valida y, si falta un dato o es ambiguo, falla con un mensaje que lista las opciones.

1. **Descubrir** (funciona antes del init, solo lee el catálogo): `listServiceDomains --search` busca service domains y `showServiceDomain --name` muestra sus agregados, operaciones y rutas.
2. **Crear el proyecto**: el init recibe `--serviceDomain`, `--aggregates` y `--operations` (`Agregado.Operación`), y los valida contra el catálogo. Los declara en `.cleanarch.yml`, pero no genera los agregados, porque sus campos los define el equipo: `generateEntity` los ubica en el contexto de su service domain. Un nombre inexistente falla con sugerencias. Sin agregados indicados, toma solo el CR; sin operaciones, todas las del agregado. Tres service domains no tienen CR (`FiduciaryAgreement`, `InteractiveHelp` y `PartyAssetDirectory`): ahí hay que indicar los agregados. Otros 16 no publican operaciones: se pueden buscar, pero crear un proyecto con ellos falla.
3. **Crecer**: `addServiceDomain` añade un service domain, o más agregados y operaciones de uno declarado, también validados.
4. **Generar endpoints**: el contexto y el agregado se infieren si solo hay uno; si hay varios, hay que indicarlos. Una operación no declarada por el micro se rechaza.

Opcional: un configurador web en el site que use el mismo catálogo y entregue el comando de init listo para copiar.

### Compatibilidad

Los cambios son aditivos: un proyecto sin la sección `standards` sigue funcionando igual. La fase 1 salió en el plugin 1.2.0 con templates v1.0.7; las fases 2 y 3, en el plugin 1.3.0 con templates v1.0.9; de la fase 4, el catálogo, la búsqueda y la elección al crear el proyecto, en el plugin 1.4.0 con templates v1.0.12. Los estándares no cambian el `schemaVersion`: unas plantillas sin `standards/index.yml` simplemente no ofrecen ninguno.

## Fases

1. **DDD base:** templates de agregados, value objects, eventos y excepciones de dominio, puerto de repositorio por agregado, reglas ArchUnit y comandos para generarlos.
2. **Mecanismo de estándares:** sección `standards` en `.cleanarch.yml`, opción `--standards` del init, `listStandards`, `addStandard` y carpeta de estándares en templates. Las opciones del init para service domain, agregados y operaciones se validan contra el catálogo, así que van en la fase 4.
3. **ISO 20022:** value objects del estándar, mensajes con la librería, mapeadores y reglas de aislamiento.
4. **BIAN v14:** catálogo, comandos de descubrimiento, validación y rutas oficiales.
