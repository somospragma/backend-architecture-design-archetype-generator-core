# Política de seguridad

## Versiones con soporte

Solo la última versión publicada del plugin `co.com.pragma.archetype-generator` en el [Gradle Plugin Portal](https://plugins.gradle.org/plugin/co.com.pragma.archetype-generator) recibe correcciones de seguridad. Si usas una versión anterior, actualiza primero.

Las plantillas tienen su propia política en el [repositorio de templates](https://github.com/somospragma/backend-architecture-design-archetype-generator-templates/security/policy).

## Cómo reportar una vulnerabilidad

**No abras un issue público.** Repórtala de forma privada desde la pestaña [Security → Report a vulnerability](https://github.com/somospragma/backend-architecture-design-archetype-generator-core/security/advisories/new) de este repositorio.

Incluye:

- La versión del plugin y de las plantillas (`templates.version` o el tag que usó).
- Los pasos para reproducirla y el impacto que ves.
- Si la conoces, una propuesta de corrección.

Te confirmamos que la recibimos, la evaluamos y te contamos cómo la vamos a corregir. Cuando la corrección esté publicada, el aviso se hace público en las [advisories del repositorio](https://github.com/somospragma/backend-architecture-design-archetype-generator-core/security/advisories), con crédito para quien la reportó si así lo quiere.

## Qué revisamos automáticamente

Cada PR y cada lunes el CI analiza el código (CodeQL), las dependencias (OSV) y los secretos (gitleaks). Los resultados están en la pestaña Security.
