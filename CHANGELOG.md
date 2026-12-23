# Changelog

Cambios del plugin `co.com.pragma.archetype-generator`. Las plantillas tienen sus propias versiones en el [repositorio de templates](https://github.com/somospragma/backend-architecture-design-archetype-generator-templates/tags).

## 1.4.0 — 2026-12-23

### Agregado

- `generateUseCase` genera los métodos de `--methods`, con sus tipos: importa los agregados y value objects del dominio y, en reactivo, devuelve `Mono` o `Flux`. Un tipo que no existe en el proyecto sale como `Object`, con un aviso.
- `generateInputAdapter --type=rest` publica los endpoints de `--endpoints`, con sus parámetros y un registro propio por cada petición y respuesta.
- `listServiceDomains` busca entre los 258 service domains de BIAN v14 y `showServiceDomain` muestra los agregados, operaciones y rutas de uno. Funcionan antes de crear el proyecto y necesitan templates `v1.0.12` o posterior.
- `initCleanArch --serviceDomain`, con `--aggregates` y `--operations`, declara lo que el proyecto implementa de BIAN, validado contra el catálogo. `addServiceDomain` lo amplía en un proyecto existente, y `generateEntity` ubica cada agregado en el contexto de su service domain.

### Cambiado

- Los casos de uso y endpoints sin implementar fallan con `UnsupportedOperationException` y 501. Antes respondían un resultado vacío que parecía correcto.
- Las rutas son las que escribes. Antes el adaptador publicaba siempre un CRUD en `/api/v1/<nombre>s`.
- Se rechazan endpoints repetidos, con dos cuerpos o con parámetros `PATH` que no están en la ruta.

### Al actualizar

- Lo ya generado no cambia. Los métodos, los endpoints y BIAN necesitan templates `v1.0.12` o posterior, que es lo que el plugin descarga por defecto. Si fijaste `templates.version` en `.cleanarch.yml`, súbelo a `v1.0.12`.
- Un proyecto que no usa BIAN no cambia.

## 1.3.0 — 2026-12-22

### Agregado

- **Estándares opcionales.** Se definen en templates (`standards/`) y el plugin ubica sus archivos y dependencias según la arquitectura. Si el estándar agrega clases al dominio, también genera el núcleo compartido (`DomainException`...) cuando falta.
- **ISO 20022**, el primer estándar: value objects de negocio (`Money`, `Iban`, `Bic`...) y traductores de `pain.001` y `pacs.008`, con la librería aislada en infraestructura. Ver la [guía](docs/iso20022.md).
- `initCleanArch --standards` los incluye al crear el proyecto. También se pueden declarar antes en la sección `standards` de `.cleanarch.yml`.
- `listStandards` muestra los disponibles y `addStandard` agrega uno a un proyecto existente.

### Al actualizar

- Los estándares necesitan templates `v1.0.9` o posterior, que es lo que el plugin descarga por defecto. Si fijaste `templates.version` en `.cleanarch.yml`, súbelo a `v1.0.9`.
- En un proyecto creado antes, ejecuta `validateStructure` después de `addStandard`. Regenera las pruebas de arquitectura; las anteriores no permiten que los adaptadores usen un estándar.
- Un proyecto que no activa estándares no cambia.

## 1.2.0 — 2026-12-15

### Agregado

- **DDD en el dominio.** `generateEntity` genera un agregado: la raíz con comportamiento y sin setters, su evento de creación y, la primera vez, el núcleo compartido (`AggregateRoot`, `DomainEvent`, `DomainException`). Vive en `domain.model.<contexto>.<agregado>` y queda declarado en la sección `domain` de `.cleanarch.yml`.
- `generateEntity --context` elige el contexto delimitado. Por defecto sale del nombre del proyecto (`payments-service` → `payments`).
- `generateValueObject` y `generateDomainEvent` generan value objects y eventos de dominio de un agregado o de un contexto.
- Los adaptadores de salida importan el agregado desde su paquete.

### Cambiado

- `generateEntity --hasId=false` se ignora: un agregado siempre tiene id.

### Corregido

- `generateEntity` usaba la plantilla reactiva también en proyectos imperativos.

### Al actualizar

- Necesita templates `v1.0.7` o posterior, que es lo que el plugin descarga por defecto. Si fijaste `templates.version` en `.cleanarch.yml`, súbelo a `v1.0.7`.
- Las entidades que ya existen en `domain.model` no cambian ni quedan bajo las reglas DDD; las nuevas salen como agregados.

## 1.1.2 — 2026-12-13

### Seguridad

- Las plantillas ya no pueden crear clases Java con `?new` ni usar `?api`. Antes una plantilla podía ejecutar comandos en la máquina que genera el proyecto (por ejemplo con `freemarker.template.utility.Execute`), y las plantillas pueden venir de cualquier repositorio configurado en `.cleanarch.yml`. Ninguna plantilla oficial usa esos built-ins.

### Cambiado

- Dependencias actualizadas: jackson-databind 2.23.0, logback-classic 1.6.6 y OkHttp 4.12.1.

## 1.1.1 — 2026-11-11

### Corregido

- El plugin genera con las plantillas de GitHub. Descarga el zip del tag una vez, lo guarda en `~/.cleanarch/templates-cache/archives/` y lo lee desde disco. La 1.1.0 buscaba los archivos fuera de la carpeta `templates/` y no podía listar los archivos de un adaptador, así que fallaba al crear el proyecto y al generar adaptadores.
- Un tag ya descargado se usa sin conexión si lo fijas con `templates.version`.

## 1.1.0 — 2026-11-11

No la uses: no puede generar con las plantillas de GitHub. Actualiza a 1.1.1.

### Cambiado

- **Las plantillas salen del último tag `v1.x.y` de templates**, no de la rama `main`. Una plantilla nueva o corregida llega con el siguiente tag de templates, sin actualizar el plugin.
- El plugin rechaza plantillas de un `schemaVersion` que no entiende, con un mensaje que dice qué hacer, en vez de generar código roto.
- Dependencias actualizadas: FreeMarker 2.3.35, jackson-databind 2.22.4, logback-classic 1.5.38, snakeyaml 2.7 y slf4j 2.0.20.

### Agregado

- `templates.version` en `.cleanarch.yml` fija un tag de templates, por ejemplo `v1.0.1`, para congelar un proyecto.
- `templates.branch` lee una rama de templates, para probar plantillas que aún no tienen tag.

### Corregido

- Los números de versión de los tags de templates se leen sin errores aunque un tag tenga un número fuera de rango.

### Al actualizar desde 1.0.x

- Cambia la versión del plugin a `1.1.1`. El plugin 1.0.x leía la rama `main` de templates, que ya no es compatible con él.
- El plugin consulta los tags de templates en la API de GitHub. Sin red, o si se alcanza el límite de la API, fija `templates.version`.
