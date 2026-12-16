# VVN — aplicaciones iOS y Android

## Contexto que se debe consultar al retomar

1. [docs/CURRENT_CONTEXT.md](docs/CURRENT_CONTEXT.md): estado vigente, decisiones
   confirmadas, contratos principales y pendientes actuales de las apps.
2. [docs/PRODUCT_RULES.md](docs/PRODUCT_RULES.md): memoria detallada de producto.
3. [docs/ITERATION_LOG.md](docs/ITERATION_LOG.md): último cierre y evidencia fechada.

Regla del usuario (8 de diciembre de 2026): todo cambio que se haga en iOS se
aplica también en Android en el mismo trabajo. Mantener iOS y Android alineados al cambiar Descubre, cards o flujos compartidos;
implementar la presentación de forma nativa en cada plataforma. No dar por
validada una plataforma por haber compilado o probado la otra. Los analíticos
móviles generales están reactivados por solicitud explícita del usuario del
7 de diciembre de 2026, en ambas apps. Las vistas de ficha conservan el mismo
conteo desde tap o enlace, sin evento adicional de apertura por link. Las
aperturas de push mantienen consentimiento y cola separados;
ver docs/PUSH_OPEN_ANALYTICS.md. Esta decisión reemplaza la pausa anterior.

## Firma de iOS (regla del usuario, 8 de diciembre de 2026)

`iosApp/VVN.xcodeproj` se genera con XcodeGen y no se versiona. La firma del target
VVN vive únicamente en `iosApp/Config/Signing-Production.xcconfig` y
`iosApp/Config/Signing-Staging.xcconfig`. Ningún cambio o PR debe declarar
`CODE_SIGN_STYLE`, `DEVELOPMENT_TEAM`, `PROVISIONING_PROFILE_SPECIFIER` ni
`CODE_SIGN_IDENTITY` en `iosApp/project.yml`, ni modificar esos xcconfig de firma,
salvo que el usuario lo pida explícitamente. Compilar en la nube con
`CODE_SIGNING_ALLOWED=NO` en lugar de ajustar la firma.

## Preferencia permanente del usuario

Antes de implementar o revisar cambios en las aplicaciones, consultar las skills
correspondientes a cada plataforma afectada:

- Diseño móvil: `mobile-design`.
- iOS: skills disponibles de Swift, SwiftUI, accesibilidad y pruebas de iOS.
- Rutas iOS instaladas fuera del catálogo de Codex (consultarlas también):
  `/Users/danielcoria/.claude/skills/swiftui-expert-skill/swiftui-expert-skill/SKILL.md`
  y `/Users/danielcoria/.claude/skills/ios-developer/ios-developer/SKILL.md`.
- Android: skills disponibles de Kotlin, Jetpack Compose, accesibilidad y pruebas
  de Android.
- Rutas Android/Kotlin instaladas fuera del catálogo de Codex:
  `/Users/danielcoria/.gemini/antigravity/skills/android-jetpack-compose-expert/SKILL.md`,
  `/Users/danielcoria/.gemini/antigravity/skills/kotlin-coroutines-expert/SKILL.md`
  y `/Users/danielcoria/.gemini/antigravity/skills/android_ui_verification/SKILL.md`.
- Núcleo compartido: skills disponibles de Kotlin Multiplatform y arquitectura
  cuando el cambio las requiera.

Leer las referencias de plataforma que incluya cada skill y aplicar sus criterios
de navegación, diseño, rendimiento y validación. Las guías web sirven como
referencia visual; adaptar la implementación a SwiftUI y Compose nativos.

Si una skill o referencia de plataforma no está instalada, indicarlo y consultar
la documentación oficial de Apple o Android para cubrir esa parte. No afirmar
que se leyó una skill o referencia inexistente.
Antes de dar una skill por ausente, buscar también en `~/.claude/skills`,
`~/.cursor/skills`, `~/.gemini/antigravity/skills`, las carpetas del proyecto
y los plugins instalados.

Esta preferencia aplica también al retomar el proyecto en una sesión nueva.

## Cierre de iteración: “travesura terminada”

Cuando el usuario diga **travesura terminada**, actualizar antes de cerrar la
iteración los MD del proyecto con las decisiones nuevas, reglas de producto,
flujos importantes, contratos de API, validaciones realizadas y pendientes que
sean útiles para futuras iteraciones. La frase citada al explicar esta regla no
activa un cierre por sí sola. Esta regla también aplica al trabajo en VVN-API y en el admin web.

Mantener [docs/PRODUCT_RULES.md](docs/PRODUCT_RULES.md) como memoria de producto de
iOS y Android. Registrar durante el trabajo las decisiones confirmadas y, al
cerrar, reconciliar las reglas vigentes: reemplazar lo que cambió, evitar reglas
contradictorias y distinguir implementado, propuesto y pendiente. En VVN-API,
mantener su AGENTS.md y sus specs correspondientes. En la web, actualizar las
reglas vigentes y la bitácora de CLAUDE.md. Consultar también
[docs/ITERATION_LOG.md](docs/ITERATION_LOG.md) para el último cierre. El hook
`UserPromptSubmit` de `.claude/settings.json` lo recuerda, como en la API y la web
(requiere `jq`); la entrada nueva va al inicio de ITERATION_LOG.md. No registrar secretos,
credenciales, tokens ni datos de prueba como contenido de producción.

Consultar esos documentos al retomar el proyecto. Actualizar código, API o
producción son acciones diferentes de documentar; la frase no autoriza por sí
sola despliegues ni cambios de datos.
