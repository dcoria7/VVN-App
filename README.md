# Vive Valle Norte — apps nativas

Apps nativas de iOS y Android para **Vive Valle Norte**, el directorio de negocios
por plaza comercial de Capital Norte y Valle Imperial, en el norte de Zapopan.

Las apps consumen **VVN-API**, con base de producción
`https://api.vivevallenorte.com/api/v1`. La web y su admin viven en
`../ClickLocalWebApp`; la API vive en `../VVN-API`. Los cambios de admin y contratos
se coordinan entre esas raíces, conservando las vistas nativas en este proyecto.

Estado documentado al 8 de diciembre de 2026. Al retomar, leer [AGENTS.md](AGENTS.md),
el [contexto vigente](docs/CURRENT_CONTEXT.md), las
[reglas de producto](docs/PRODUCT_RULES.md) y el
[último cierre](docs/ITERATION_LOG.md). Las comprobaciones fechadas no sustituyen
la verificación del entorno antes de publicar.

**Los analíticos generales móviles están reactivados** desde la solicitud del
7 de diciembre de 2026 en ambas apps. Las vistas de ficha cuentan igual desde
tap o enlace, sin evento adicional por apertura de link. Las aperturas de push
conservan consentimiento y cola separados
([detalle](docs/PUSH_OPEN_ANALYTICS.md)). Cambiar esta decisión requiere solicitud
explícita del usuario.

```
VVN app/
├── shared/      Núcleo Kotlin Multiplatform: modelos, reglas, datos, ViewModels
├── androidApp/  Jetpack Compose + Material 3
├── iosApp/      SwiftUI (proyecto generado con XcodeGen)
├── fixtures/    Datos reales capturados + golden fixtures de las reglas
└── scripts/     Captura de fixtures y overlay de desarrollo
```

## Arquitectura

**Núcleo compartido en Kotlin Multiplatform, vistas 100 % nativas.** No hay ni una
pantalla compartida: Android es Compose puro y iOS usa SwiftUI puro. Lo que se
unifica es la lógica; la navegación, los gestos, los iconos y los diálogos
divergen por sistema a propósito.

El núcleo no solo guarda modelos: **toma las decisiones**. Calcula el estado
abierto/cerrado, resuelve el gate Pro, ordena y agrupa las listas, filtra la
búsqueda y proyecta `VenueCard` / `VenueDetailState` con las secciones ya
decididas. La UI solo pinta. Esa frontera es deliberada: la web terminó con
**dos** reglas distintas de capado de ficha justo porque la decisión vivía en la
capa de vista.

## Qué se construyó

| | Estado |
|---|---|
| Núcleo compartido de directorio, fichas, promociones y Descubre | Implementado |
| Tests del núcleo | Último reporte registrado: 186 aprobadas y una integración opcional omitida; no se repitió la suite por el cierre documental. |
| Golden tests de paridad contra el TypeScript de la web | ✅ 244 casos |
| Android: Descubre, Explorar, Más y fichas, corriendo en emulador | ✅ |
| iOS: Descubre, Explorar, Más y fichas, corriendo en simulador | ✅ |
| Descubre administrable | Nueve secciones con orden y ocultación remotos, paginación y caducidad local. |
| Patrocinados y emprendedores | Cards y sheets nativos; emprendedores exclusivos de Descubre. |
| Mi negocio | Acceso privado Pro y edición nativa por apartados; presentación neutra en ambas apps. |
| Más | Preferencias, negocios, información de VVN, ayuda y privacidad; sin selector de fraccionamiento. |
| Tests de UI de iOS | Últimas pruebas aprobadas: promociones compactas sin recorte, emprendedores con sheet y exclusión de Explorar, Más sin selector y acceso a Mi negocio. No equivale a ejecutar toda la suite. |

### Reglas portadas (`shared/.../rules/`)

| Archivo | Equivalente en la web |
|---|---|
| `VenueHours.kt` | `src/lib/venue-hours.ts` |
| `VenueGate.kt` | `isFichaLocked` de `src/services/venues.ts` |
| `VenueRating.kt` | `src/lib/venue-rating.ts` |
| `Promotions.kt` | `src/services/promotions.ts` + `formatPromoValidity` |
| `DailyUpdateFreshness.kt` | `src/lib/daily-update-fresh.ts` |
| `VenueCategory.kt` | `src/lib/venue-category.ts` |
| `VenueSearch.kt` + `TextFold.kt` | `src/lib/venue-search.ts` |
| `WhatsAppPhone.kt` | `normalizeWhatsAppPhone` de `VenueDetail.tsx` |
| `VenuePath.kt` | `src/lib/venue-path.ts` |
| `VenueSort.kt` | orden de `getVenuesByFraccionamiento` + `VvnFraccBrowser` |
| `Directions.kt`, `ExternalLinks.kt` | `directions-url.ts`, `instagram-url.ts`, … |

### Decisiones de producto tomadas

- **Gate Pro canónico: `isFichaLocked`.** `isPro = plaza_id == null || is_premium`.
  Capa solo a los locales de plaza; un suelto del coto (un Oxxo sin plaza) se ve
  completo. Es lo que documenta el SPEC (5.7 y 17.3). **La web sigue teniendo las
  dos reglas** — ver "Pendientes en el repo web".
- **El estado abierto/cerrado se recalcula cada minuto** mientras la pantalla
  está visible, alineado al borde del minuto en hora de Guadalajara. La web lo
  congela hasta el próximo render. Con la API cacheando 300 s esto deja de ser un
  lujo y pasa a ser necesario.
- **El selector de fraccionamiento es preferencia persistente**, no navegación.
  Solo aparece en Explorar: Capital Norte / Valle Imperial. Al cambiar se conserva
  la búsqueda y el filtro; los datos anteriores se limpian mientras carga. Más
  conserva acceso del propietario, preferencias, información y ayuda, sin selector.
  El menú lateral web no se porta.
- **Mapa:** MapLibre + tiles de OpenStreetMap en Android (lo mismo que la web),
  MapKit en iOS. Sin API key, sin cuota.

## Cómo construir

Requisitos: **JDK 17** (AGP 9.3 lo exige), Xcode 26.2+, Android SDK con la
plataforma 37 instalada.

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
```

### Tests del núcleo

```bash
./gradlew :shared:allTests
```

Corre en el simulador de iOS **y** en la JVM del host. Que corra en los dos
importa: Kotlin/Native y `java.time` tienen implementaciones distintas de zonas
horarias, y el estado abierto/cerrado depende de eso.

### Android

```bash
./gradlew :androidApp:assembleStagingDebug
```

Para instalar en un emulador ya arrancado:

```bash
adb install -r androidApp/build/outputs/apk/staging/debug/androidApp-staging-debug.apk
```

Para ejecutar con la API publicada:

```bash
./gradlew :androidApp:assembleProductionDebug \
  -Pvvn.productionApiBaseUrl=https://api.vivevallenorte.com/api/v1
adb install -r androidApp/build/outputs/apk/production/debug/androidApp-production-debug.apk
```

Staging requiere una API de ese ambiente; por defecto apunta al host local desde
el emulador. Los comandos anteriores conservan datos con `install -r`.

### iOS

```bash
brew install xcodegen          # una sola vez
cd iosApp && xcodegen generate # regenera VVN.xcodeproj
open VVN.xcodeproj
```

El `.xcodeproj` **no se versiona**: sale de `iosApp/project.yml`.
Producción usa `com.dc.vvn`, el mismo identificador que la app instalada en
el iPhone de revisión. La firma (estilo manual, Team y perfil) vive en
`iosApp/Config/Signing-Production.xcconfig` y `Signing-Staging.xcconfig`, así que
`xcodegen generate` ya no la reinicia. No la cambies en Xcode ni en `project.yml`;
para un ajuste solo en tu Mac usa `Signing-<Ambiente>.local.xcconfig` (ignorado por git).
Configura la URL de producción en el archivo local indicado más abajo.

Desde la línea de comandos:

```bash
cd iosApp
xcodebuild -project VVN.xcodeproj -scheme VVN-Staging \
  -configuration StagingDebug -destination 'generic/platform=iOS Simulator' \
  -derivedDataPath build-ios CODE_SIGNING_ALLOWED=NO build
```

El proyecto tiene una fase previa que corre `:shared:assembleVvnKitReleaseXCFramework`
antes de compilar Swift. Es lenta la primera vez y casi gratis después; sin ella
un cambio en Kotlin no llegaría a iOS y se depuraría contra un framework viejo.

#### Tests de UI

```bash
cd iosApp
xcodebuild test -project VVN.xcodeproj -scheme VVN-Staging \
  -configuration StagingDebug \
  -destination 'platform=iOS Simulator,name=iPhone Air' \
  -only-testing:VVNUITests/VerticalSliceTests/testMasSinSelectorYAccesoMiNegocio \
  -resultBundlePath build-ios/more-owner.xcresult \
  -derivedDataPath build-ios CODE_SIGNING_ALLOWED=NO
```

Verifican lo que los tests del núcleo no pueden ver: que la lista agrupa, que se
abre una ficha, que el gate Pro pinta lo que debe y que los tres tabs
llegan a su destino. El ejemplo usa StagingDebug y ejecuta únicamente Más →
Mi negocio sin vincular un dispositivo. Generar primero los fixtures que utiliza
el setup de la suite y elegir un simulador instalado. Las pruebas de carruseles
que requieren una API local aislada se señalan en su código; no ejecutarlas contra
producción con escrituras de prueba. Las capturas quedan adjuntas al `.xcresult`:

```bash
xcrun xcresulttool export attachments --path build-ios/more-owner.xcresult --output-path /tmp/shots
```

### Regenerar el XCFramework a mano

```bash
./gradlew :shared:assembleVvnKitReleaseXCFramework
```

Produce `shared/build/XCFrameworks/release/VvnKit.xcframework`, que Swift importa
como `import VvnKit`. SKIE lo procesa para que las `sealed class` lleguen a Swift
como enums con `switch` exhaustivo y los `Flow` como `AsyncSequence`.

Solo se compilan `iosArm64` (dispositivo) e `iosSimulatorArm64`. En un Mac Intel
hay que agregar `iosX64()` en `shared/build.gradle.kts`.

## El puente con Swift

`shared/.../interop/SwiftInterop.kt` existe por dos límites concretos de
Kotlin/Native y SKIE, y está ahí para que no ensucien el núcleo:

1. **SKIE convierte los `Flow` a `AsyncSequence` solo en funciones de nivel
   superior.** Una propiedad de clase o una función miembro llegan a Swift como
   el `StateFlow` crudo, que habría que recolectar a mano. Por eso
   `exploreStateFlow(viewModel:)` es una función suelta.
2. **Los argumentos por default de Kotlin no cruzan a Objective-C.** Desde Swift,
   `ExploreViewModel(...)` exigiría pasar también el reloj y el `CoroutineScope`.
   Las fábricas `make…` fijan los defaults de un lado solo.

Compose recolecta los `StateFlow` directamente. Ambas plataformas sí usan
`makeRepository`, que centraliza la habilitación de analíticos.

## Datos del directorio

La API móvil vive en [VVN-API](../VVN-API/README.md). Las dos apps pueden leer
la lista de fraccionamientos, el directorio por zona y la ficha de negocio a
través del mismo cliente KMP. Staging y production se seleccionan al compilar; HTTP es la fuente por defecto.

### Staging y production

Hay dos ambientes del producto. Debug/Release describen la compilación y no son
ambientes adicionales. Ambos usan VVN-API; las apps nunca llevan credenciales de
Supabase ni del operador. El cliente exige `X-Vvn-Environment` coincidente antes
de consumir una respuesta y verifica el ambiente antes de su primer POST.

| | Staging | Production |
|---|---|---|
| API | Local por defecto, conectada a `vvn-pruebas` | `https://api.vivevallenorte.com/api/v1` |
| Android | `com.clicklocal.vvn.staging` | `com.clicklocal.vvn` |
| iOS (plantilla) | `com.dc.vvn.staging` | `com.dc.vvn` |
| Datos y visitante | Preferencias independientes por instalación | Preferencias independientes por instalación |

**API local:** desde VVN-API, `npm run build:staging` y `npm run start:staging`.

**Android:** `./gradlew :androidApp:assembleStagingDebug` usa
`http://10.0.2.2:3123/api/v1` en el emulador. Para otro servidor, pasar
`-Pvvn.stagingApiBaseUrl=https://HOST-STAGING/api/v1`. Production usa
`-Pvvn.productionApiBaseUrl=https://api.vivevallenorte.com/api/v1` y tareas
`:androidApp:assembleProductionRelease`; sin esa URL la compilación se bloquea.
Staging Release también exige HTTPS. Las URL deben ser diferentes.

**iOS:** regenerar con `cd iosApp && xcodegen generate` y elegir `VVN-Staging`
o `VVN-Production`. El esquema fija StagingDebug/ProductionDebug al ejecutar y
StagingRelease/ProductionRelease al archivar. Staging Debug usa
`http://127.0.0.1:3123/api/v1` en simulador. Para un servidor público, crear
`iosApp/Config/Staging.local.xcconfig` o `Production.local.xcconfig` con:

```xcconfig
VVN_API_BASE_URL = https:/$()/api.vivevallenorte.com/api/v1
```

El ejemplo corresponde a Production; Staging debe usar su propia API y nunca la
base de producción. Estos archivos locales están ignorados. Production exige HTTPS y URL explícita;
no usa fixtures ni variables de ejecución de Xcode para elegir servidor.

Los fixtures son una opción explícita de Staging Debug: Android usa
`-Pvvn.useFixtures=true` y iOS `VVN_USE_FIXTURES=1` en el esquema. No se activan
como recuperación de un error de red. Los tests de UI existentes los seleccionan
explícitamente.

### Servicios del cliente compartido

`HttpVvnDataSource` cubre directorio, fraccionamiento, plaza, parque, ficha,
resolución de enlaces, configuración, feed, cupones, blog y `/descubre`; también estadísticas
(de negocio, plaza/parque y promociones), lectura/envío de calificaciones y track.
Los resultados de ratings conservan `sum`/`count` nulos cuando el voto ya fue
guardado. Los errores conservan código, estado y Retry-After; no se reintentan
escrituras. Push devuelve `unavailable` localmente y no transmite tokens mientras
el servidor mantenga bloqueada la ruta.

Explorar, ficha, Cupones y Descubre ya consumen HTTP por defecto. Cupones agrupa ofertas
vigentes por negocio según el fraccionamiento de Explorar y permite abrir la ficha,
copiar el código y compartir. Descubre muestra los avisos de toda la zona y las
novedades de los negocios publicadas en las últimas 24 horas. Descubre es la primera pestaña y pantalla inicial, con icono de Home. Su
encabezado plano muestra la marca, sin fecha, texto de comunidades ni título
de bienvenida. No tiene buscador. La barra inferior contiene Descubre, Explorar
y Más; Cupones se abre desde «Ver todas» dentro de Descubre. Incluye una selección de hasta tres
ofertas vigentes de negocios distintos, usando la primera página de `/cupones`
de toda la zona. Cada oferta abre la ficha de su negocio. La instrumentación de vistas corresponde a la presentación de tarjetas y se
deduplica por instancia de Descubre; el envío sigue sujeto a la pausa global. Ofertas y feed
cargan y se reintentan por separado; el refresco conserva el contenido previo
si una consulta falla. Los bloques vacíos muestran un mensaje explícito; las historias no llevan título.
Destacados, patrocinados y emprendedores consultan `/descubre` al entrar y al
refrescar. Su posición real depende de `section_order` y `hidden_sections` del
admin; no hay posiciones fijas. Destacados abre la ficha nativa; patrocinados abre
un sheet con imagen, título y texto del admin, y su CTA abre la ficha o destino
HTTPS. Emprendedores abre su propio sheet de información y contactos. Los tres
carruseles se omiten por completo sin contenido activo y vigente. Los errores de red ofrecen reintento. El núcleo retira
las promociones vencidas y las novedades de más de 24 horas al cambiar el minuto.
Las fotos se muestran completas en el visor de historias, sin recortar carteles.
El scroll de Descubre no repite las actualizaciones en una sección de novedades.
Las historias reutilizan las actualizaciones del día con foto de `/feed`: una
foto vigente por negocio, identificada por negocio y fecha de actualización.
El círculo abre un visor de foto completa con avance de 8 segundos tras cargar
la imagen, pausa/reanudación, anterior/siguiente, cierre y acceso a la ficha.
El avance se pausa mientras carga o la aplicación no está activa. La historia
caduca a las 24 horas de la publicación, incluso si el visor sigue abierto.
Actualizar la foto del día reemplaza la historia anterior; las actualizaciones
de solo texto se conservan en la ficha del negocio y no generan un círculo de historia. No requiere un endpoint nuevo ni registra
la visualización como una apertura de ficha. Se conserva el placeholder cuando
no hay fotos vigentes. Un editor independiente de historias y varias fotos por
negocio quedan para una evolución posterior. Eventos, vacantes, propiedades y pasaporte siguen
como futuras fases. Más contiene Mi negocio y las páginas de ayuda, contacto y
privacidad; el selector de fraccionamiento permanece solo en Explorar.
`api` en el contenedor es el
punto para conectar esas operaciones. El cliente comparte una identidad por
dispositivo y ambiente mediante `X-Visitor-Id`. Las calificaciones ya la usan
para reconocer el voto anterior; los futuros servicios de fidelidad pueden
leer la misma cabecera. La ficha consulta el voto propio al tocar «Calificar
negocio» y permite corregirlo. El promedio público aparece a partir de tres votos.

Las cards de ofertas conservan el título original, precio debajo, descripción
real y nombre del negocio. La tipografía final usa título de 22 y precio de 20,
con altura compacta consistente al deslizar; sin flecha, divisor ni texto de CTA.
Ver [el contexto vigente](docs/CURRENT_CONTEXT.md) para los detalles visuales.

En iOS el UUID se guarda en el Keychain y se migra el valor previo de
`UserDefaults` al abrir la actualización. En Android se deriva un UUID a partir
de `ANDROID_ID` y el ambiente. El UUID aleatorio de las builds Android anteriores
no tiene correspondencia con el nuevo; para conservar votos históricos de esas
builds haría falta vincular ambos identificadores en el servidor. El cliente no
envía escrituras si la identidad no está disponible.

Para repetir la integración con la API local activa y sus fixtures de staging:

```sh
VVN_STAGING_FIXTURES="../VVN-API/.test-results/supabase-fixtures.json" ./gradlew :shared:testAndroidHostTest --rerun-tasks
```

Sin esa variable, el test de integración real se omite; las pruebas unitarias
siguen corriendo sin red. La integración exige el manifiesto de `vvn-pruebas` y
usa exclusivamente la API local con cabecera staging.

### Dónde viven los fixtures

El repositorio público excluye las capturas JSON del catálogo y sus copias.
Un clon nuevo usa VVN-API por defecto. Para activar el modo fixtures o ejecutar
las pruebas que los requieren, genera los datos con los pasos de esta sección.

| Archivo | Qué es |
|---|---|
| `fixtures/fraccionamientos.json` | Los dos cotos |
| `fixtures/fracc-<slug>.json` | Payload del home de Explorar (negocios, plazas, parques, avisos) |
| `fixtures/venue-details.json` | Las 108 fichas completas |
| `fixtures/dev-overlay.json` | **Datos sintéticos**, solo desarrollo (ver abajo) |
| `fixtures/rules.json` | Golden fixtures: entrada→salida de cada regla, generado por la web |

Los de datos van en `androidApp/src/main/assets/fixtures/` y en el bundle de iOS.
No se incrustan como constantes de Kotlin: pesan ~520 KB y un
literal de String mayor a 64 KB no cabe en el pool de constantes de la JVM.

Para regenerarlos desde Supabase (solo lectura, clave publishable):

```bash
python3 scripts/capture_fixtures.py
python3 scripts/make_dev_overlay.py
./scripts/sync-fixtures.sh
```

### Por qué existe `dev-overlay.json`

El overlay cubre estados que una captura real puede no contener: ficha Pro,
menú, galería, promociones vigentes/vencidas, distintos CTA y calificaciones a
ambos lados del umbral. Es una herramienta local con datos sintéticos, no un
informe del contenido actual de producción. La afirmación inicial de que no había
negocios Pro ni promociones correspondía a la captura de arranque y quedó superada.

Solo se utiliza al seleccionar explícitamente el modo fixtures de Staging Debug;
no modifica Supabase ni se publica como contenido real. Ver
`scripts/make_dev_overlay.py` y los pasos de regeneración anteriores.

## Golden tests: la paridad con la web

`../ClickLocalWebApp/scripts/export-rule-fixtures.ts` ejecuta las implementaciones
de TypeScript del sitio y emite 244 pares entrada→salida:

```bash
cd ../ClickLocalWebApp
node --env-file=.env.local --import tsx scripts/export-rule-fixtures.ts
cp fixtures/rules.json "../VVN app/fixtures/rules.json"
```

`GoldenParityTest` corre el puerto de Kotlin contra ese JSON. Si alguien cambia
una regla en la web y regenera el archivo, estos tests se caen. **Es lo único que
evita que las apps se queden viejas en silencio.**

Si `fixtures/rules.json` no existe, los golden tests se saltan en vez de fallar.

La ficha nativa conserva la portada y une el cuerpo mediante esquinas curvas.
La información usa una superficie continua con separadores, estado de solo
lectura verde/gris y “Actualizado hace” según la edición, estado o novedad más
reciente. Calificación muestra las cinco estrellas y consulta el voto propio al
presentarse; solo tocar una estrella escribe un voto.

## Estado y pendientes

| Área | Estado |
|---|---|
| **Swimlanes de Descubre** | Implementados. `/descubre` respondió 200 con nueve secciones y contenido en los tres carruseles al cierre del 1 de diciembre; conciliar migraciones antes de nuevos cambios de esquema. |
| **Push** | Cliente implementado en ambas apps (FCM/APNs) con consentimiento separado; entrega real desde Admin → Notificaciones VVN pendiente de prueba en dispositivos |
| **Caché offline** | SQLDelight detrás de `VvnRepository` |
| **Deep links** | Recepción HTTPS y navegación implementadas en ambas apps; asociación del dominio y prueba en dispositivo pendientes |
| **Métricas nuevas** | Impresiones, aperturas/clics y `sponsored_detail_open` con campaña instrumentados; envío reactivado el 7 de diciembre. Reporte por campaña pendiente. |
| **Agenda y Pasaporte** | Agenda pendiente: la API aún no ofrece fechas estructuradas. Pasaporte con presentación nativa en ambas apps; emisión del QR y sellos dependen de VVN-API. |
| **Onboarding** | Implementado en ambas apps y en revisión ([PR #4](https://github.com/dcoria7/VVN-App/pull/4)); falta prueba visual e interactiva. |

**Analíticos generales reactivados** por solicitud del usuario del 7 de diciembre
de 2026, en staging y producción, sin reconstrucción histórica. El interruptor
compartido vive en `makeRepository` (`SwiftInterop.kt`); cambiarlo requiere
solicitud explícita.

Con los analíticos reactivados, las apps registran `app_open` y `tab_select` en `/track`. Las aperturas de
ficha, toques de WhatsApp o sitio, vistas de promociones y copias de cupón
usan `/stats/*`, que también actualiza los contadores. Las vistas se
deduplican por instancia de pantalla y las de promociones se envían en lotes
de hasta 100. La API registra la plataforma con `X-Platform`. Explorar envía
`search` y `search_no_results` con el término normalizado y el fraccionamiento
activo. Espera 900 ms sin cambios y deduplica cada término por fraccionamiento
durante la instancia de Explorar. Un filtro de giro no cuenta como falta de
oferta si hay un negocio que coincide en el fraccionamiento.

### Atribución de enlaces compartidos

Los enlaces de fichas y promociones que se comparten desde las apps mantienen
la ruta pública de la ficha y agregan `utm_medium=share`. `utm_source` vale
`vvn_ios` o `vvn_android`, con sufijo `_staging` para pruebas.
`utm_content` distingue `venue` de `promotion`. Queda pendiente capturar las
entradas por campañas en el panel propio y segmentar ahí por fuente.

### Fase 02: enlaces entrantes en las apps

Las apps preparan enlaces canónicos `https://www.vivevallenorte.com/venue/{slug-o-uuid}`
y conservan los anteriores sin www; validan dominio,
protocolo y ruta en KMP y consultan `/venues/resolve?path={segmento}` antes de abrir
la ficha. Android maneja arranque y `onNewIntent`; iOS usa `onOpenURL` y presenta
la ficha en una hoja con cierre. Los errores dejan disponible la navegación normal.

iOS también acepta `https://app.vivevallenorte.com/app`, que usa la hoja «Descarga la
app» de la web para abrir la app si ya está instalada (si no, el servidor manda a
App Store). Ese enlace solo abre la app en su pantalla actual: no resuelve ficha ni
muestra error. La web lo activa con `NEXT_PUBLIC_VVN_APP_LINK_HOST` después de
publicar esta versión.

Se guardan localmente el primer y último enlace resuelto en las preferencias de
cada ambiente: ruta y `utm_source`, `utm_medium`, `utm_campaign`, `utm_content`,
`utm_term` (hasta 120 caracteres cada uno). No se guarda la URL completa ni otros
parámetros. Una fuente ausente permanece nula/desconocida. Esto es contexto local
de enlaces, **no atribución de ventas**, ni implementa aún ventanas de atribución.
No se envía todavía a `analytics_events`: falta acordar el evento y el contrato
de contexto con VVN-API; no reutilizar `app_open` o `venue_view` para evitar
distorsionar sus conteos. El 6 de diciembre se habilitó el conteo de vistas de
ficha y el 7 de diciembre el usuario reactivó los analíticos generales de ambas
apps. El contexto de enlaces sigue siendo local y no se envía.

Universal Links iOS: AASA publicado en www (PR web #126), confirmado HTTP 200
público y CDN de Apple. Nueva build iOS firmada e instalada en iPhone DC16, conservando datos. Android: APK directa compilada y firma comprobada; PR web
#127 publicado con assetlinks.json para ese certificado, HTTP 200 público sin
redirect y contenido comprobado. Android declara solo www;
KMP acepta www/apex, compartiendo enlaces nuevos con www. Apex antiguo y Play
App Signing requieren configuración adicional. El usuario confirmó apertura del enlace compartido en iPhone; prueba física
Android pendiente. Ver [estado y evidencia](docs/deep-links/README.md).

Prueba manual cuando las asociaciones estén listas: abrir desde Notas/Mensajes
un enlace a un negocio existente con `?utm_source=prueba&utm_campaign=apertura`,
con la app cerrada y abierta; comprobar ficha, cierre/regreso y preferencias.
Repetir con un negocio inexistente y sin conexión para comprobar el mensaje de
error. Los fixtures no implementan resolución de slugs; usar la API de staging.

**Pospuesto para una etapa posterior:** medir dispositivos únicos. VVN-API
guardará un hash del `X-Visitor-Id` en los eventos relevantes. El panel
mostrará dispositivos únicos por negocio, periodo y plataforma. Las
instalaciones que regresan se podrán medir cuando haya historial suficiente.
Los eventos anteriores seguirán contando como interacciones, sin un
identificador para deduplicarlos. Validar primero en staging.

## Bugs encontrados al construir

Dos defectos reales que salieron al correr las apps, ya corregidos. Se anotan
porque el mismo patrón puede repetirse:

- **El `SearchBar` de Material 3 revienta dentro de un `LazyVerticalGrid`.** Al
  expandirse pide altura sin límite y la celda le da una fija:
  `Can't represent a width of 996 and height of 661538214 in Constraints`. Va
  fuera de la cuadrícula.
- **En SwiftUI, una `Image` con `scaledToFill()` arrastra el layout.** Propone su
  tamaño intrínseco y hace que la celda crezca más ancha que la columna, con las
  tarjetas saliéndose de la pantalla. Se dibuja dentro de un `Color.clear` en
  `overlay`, que es lo que hace `RemoteImage`.

## Deuda conocida

- **`android.builtInKotlin`**: AGP 9 activa Kotlin integrado por default y eso
  choca con `kotlin-android`. `androidApp` ya está migrado al modo nuevo, así que
  no hace falta ninguna bandera de transición. `:shared` usa
  `com.android.kotlin.multiplatform.library`, que es el camino soportado en AGP 9.
- **`compileSdk` 37, `targetSdk` 36**: subir `compileSdk` fue necesidad técnica
  (21 librerías de AndroidX lo exigen en su metadata de AAR). Subir `targetSdk`
  cambia comportamiento en tiempo de ejecución y es una decisión aparte, que hay
  que verificar en dispositivo.
- **Tiles de OpenStreetMap**: `tile.openstreetmap.org` es infraestructura donada
  y su política pide no apoyarse en ella para apps de terceros. La web ya lo hace
  y esto mantiene la paridad, pero antes de publicar conviene un proveedor propio.
  Solo se cambia `OSM_STYLE` en `map/VenueMap.kt`.
- **APK debug de ~70 MB**: son las librerías nativas de MapLibre para cuatro ABIs
  más los fixtures, sin R8. El release con minificación y splits por ABI baja
  muchísimo. Falta medirlo.
- **Arranque en frío de ~8 s en el emulador**: build de debug, sin R8 y sin
  baseline profile. Falta medir en un release y en dispositivo real.

## Pendientes en el repo web

Hallazgos históricos al portar las reglas. Comprobar su vigencia en el repositorio
web antes de intervenir; esta lista no es una auditoría actual de ese proyecto.

1. **El gate Pro sigue divergiendo.** `VenueDetail.tsx:774` usa
   `!isVvn || is_premium`; `services/venues.ts:96` usa
   `plaza_id != null && !is_premium`. Difieren para los sueltos del coto. El
   núcleo ya eligió `isFichaLocked`; falta alinear `VenueDetail.tsx` para que la
   web y las apps capen lo mismo.
2. **`normalizeWhatsAppPhone` convierte números de EEUU en mexicanos.**
   `+1 415 555 2671` son 11 dígitos que empiezan con "1", así que cae en la rama
   de marcado nacional mexicano antes que en la de otros países y sale como
   `+52 415 555 2671`. El puerto replica el bug a propósito, para que la app y el
   sitio no abran chats distintos. El arreglo va en la web primero.
3. **Comentario desactualizado en `venue-search.ts`.** Dice que el score difuso
   rescata `"Ozzo" → "Oxxo"`; no es cierto, son dos sustituciones y el umbral es
   de una. El golden lo confirma con 0.
4. **Extraer dos funciones puras de `VenueDetail.tsx`.** `formatPromoValidity` y
   `normalizeWhatsAppPhone` viven dentro de un componente cliente de 1281 líneas
   con imports de CSS, así que no se pueden importar desde el script de fixtures
   y son las **únicas dos reglas sin golden test**. Moverlas a `src/lib/` cerraría
   ese hueco y le haría bien al componente.
5. **`vvn_announcements`**: la columna se llama `body` y el tipo la expone como
   `text`. La API tiene que respetar el nombre del tipo; el script de captura ya
   lo hace, y un test lo verifica.

### Descubre: publicaciones, planes y Pasaporte VVN

- “Qué pasa en la zona” muestra hasta seis publicaciones editoriales en tarjetas compactas con scroll horizontal de VVN-API (`GET /blog`).
- “Planes para el fin de semana” permanece como sección independiente con estado vacío. La API aún no ofrece una agenda con fechas estructuradas; las guías se muestran en el blog, sin convertirlas en planes.
- La lectura es nativa y carga `GET /blog/{slug}`. Las referencias `@venue` se presentan con los nombres resueltos que entrega ese endpoint.
- Publicaciones, historias y ofertas tienen cargas y errores independientes. Cada sección conserva el contenido previo si falla una actualización.
- “Tu pasaporte VVN” muestra sellos, premio, canje y progreso con el diseño nativo; la emisión del QR y el registro de sellos dependen de VVN-API. Reglas en [docs/PASAPORTE_VVN.md](docs/PASAPORTE_VVN.md).

## Zona emprendedores

Sección exclusiva de Descubre, con registros independientes del directorio.
Foto 4:3 del mismo tamaño que la de los venues, con nombre y descripción de una
línea debajo. Abre un sheet nativo con imagen completa, párrafos y contactos
opcionales. No crea fichas de venues ni aparece en Explorar. Gestión en
`/admin/emprendedores` y orden/ocultación en `/admin/descubre`. API publica
`entrepreneurs` y su cursor independiente. La respuesta pública del cierre del
1 de diciembre ya incluyó contenido; verificar el historial real antes de volver
a aplicar migraciones. Reglas en
[docs/PRODUCT_RULES.md](docs/PRODUCT_RULES.md).

## Mi negocio: propietarios Pro

Más → Mi negocio permite vincular una instalación con una ficha Pro mediante el
QR emitido desde ese negocio en el admin. El dueño puede editar la ficha por
apartados, administrar fotos, catálogo, menú/servicios, promociones y novedad.
Un negocio por instalación y hasta tres teléfonos por negocio; nuevo QR al cambiar de teléfono o
renovar después de un vencimiento. Diseño con cabecera, tarjetas y textos neutros,
sin texto verde, también en formularios. Las credenciales se conservan en Keychain
ThisDeviceOnly/Android Keystore, fuera de backups. API privada y Storage se
verificaron en staging; no inferir el estado actual de todos sus despliegues desde
una compilación móvil. Revisión visual de dashboard/formularios con vinculación
real y distribución en tiendas pendientes. Reglas y evidencia en [docs/PRODUCT_RULES.md](docs/PRODUCT_RULES.md)
y contrato en [VVN-API](../VVN-API/specs/OWNER-ACCESS.md).
