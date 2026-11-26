# Vive Valle Norte — apps nativas

Apps nativas de iOS y Android para **Vive Valle Norte**, el directorio de negocios
por plaza comercial de Capital Norte y Valle Imperial, en el norte de Zapopan.

La fuente de verdad del producto es el repo web
(`../ClickLocalWebApp`, Next.js + Supabase). Este proyecto **no lo modifica**,
salvo un script de exportación de fixtures que se explica más abajo.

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
pantalla compartida: Android es Compose puro y iOS será SwiftUI puro. Lo que se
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
| Núcleo compartido con todas las reglas portadas | ✅ |
| Tests del núcleo | 123 pruebas unitarias en JVM y una integración real opt-in; 124 pasaron en staging. Framework iOS y app Swift compilados. |
| Golden tests de paridad contra el TypeScript de la web | ✅ 244 casos |
| Android: Explorar + Ficha + 4 pestañas, corriendo en emulador | ✅ |
| iOS: la misma rebanada vertical, corriendo en simulador | ✅ |
| Tests de UI de iOS con fixtures | 5 casos. Pendiente correr la suite tras conectar VVN-API. |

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
- **El selector de fraccionamiento es preferencia persistente**, no un control
  que navega. El menú lateral de la web (`VvnMenu`) no se porta.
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
./gradlew :androidApp:assembleDebug
```

Para instalar en un emulador ya arrancado:

```bash
adb install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
```

### iOS

```bash
brew install xcodegen          # una sola vez
cd iosApp && xcodegen generate # regenera VVN.xcodeproj
open VVN.xcodeproj
```

El `.xcodeproj` **no se versiona**: sale de `iosApp/project.yml`. Un pbxproj a
mano es ilegible en un diff y produce conflictos en cada archivo nuevo.

Desde la línea de comandos:

```bash
cd iosApp
xcodebuild -project VVN.xcodeproj -scheme VVN -sdk iphonesimulator \
  -destination 'platform=iOS Simulator,name=iPhone 17 Pro' \
  -derivedDataPath build-ios CODE_SIGNING_ALLOWED=NO build
```

El proyecto tiene una fase previa que corre `:shared:assembleVvnKitReleaseXCFramework`
antes de compilar Swift. Es lenta la primera vez y casi gratis después; sin ella
un cambio en Kotlin no llegaría a iOS y se depuraría contra un framework viejo.

#### Tests de UI

```bash
cd iosApp && xcodebuild test -project VVN.xcodeproj -scheme VVN \
  -destination 'platform=iOS Simulator,name=iPhone 17 Pro' \
  -derivedDataPath build-ios CODE_SIGNING_ALLOWED=NO
```

Verifican lo que los tests del núcleo no pueden ver: que la lista agrupa, que se
abre una ficha, que el gate Pro pinta lo que debe y que las cuatro pestañas
llegan a algún lado. Las capturas quedan adjuntas al `.xcresult`:

```bash
xcrun xcresulttool export attachments --path build-ios/slice.xcresult --output-path /tmp/shots
```

### Regenerar el XCFramework a mano

```bash
./gradlew :shared:assembleVvnKitXCFramework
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

Compose no usa nada de ese archivo: lee las propiedades directamente.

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
| API | Local por ahora, conectada a `vvn-pruebas` | Pendiente de URL pública real |
| Android | `com.clicklocal.vvn.staging` | `com.clicklocal.vvn` |
| iOS | `com.clicklocal.vvn.staging` | `com.clicklocal.vvn` |
| Datos y visitante | Preferencias independientes por instalación | Preferencias independientes por instalación |

**API local:** desde VVN-API, `npm run build:staging` y `npm run start:staging`.

**Android:** `./gradlew :androidApp:assembleStagingDebug` usa
`http://10.0.2.2:3123/api/v1` en el emulador. Para otro servidor, pasar
`-Pvvn.stagingApiBaseUrl=https://HOST-STAGING/api/v1`. Production usa
`-Pvvn.productionApiBaseUrl=https://HOST-PRODUCTION/api/v1` y tareas
`:androidApp:assembleProductionRelease`; sin esa URL la compilación se bloquea.
Staging Release también exige HTTPS. Las URL deben ser diferentes.

**iOS:** regenerar con `cd iosApp && xcodegen generate` y elegir `VVN-Staging`
o `VVN-Production`. El esquema fija StagingDebug/ProductionDebug al ejecutar y
StagingRelease/ProductionRelease al archivar. Staging Debug usa
`http://127.0.0.1:3123/api/v1` en simulador. Para un servidor público, crear
`iosApp/Config/Staging.local.xcconfig` o `Production.local.xcconfig` con:

```xcconfig
VVN_API_BASE_URL = https:/$()/HOST-DEL-AMBIENTE/api/v1
```

Estos archivos locales están ignorados. Production exige HTTPS y URL explícita;
no usa fixtures ni variables de ejecución de Xcode para elegir servidor.

Los fixtures son una opción explícita de Staging Debug: Android usa
`-Pvvn.useFixtures=true` y iOS `VVN_USE_FIXTURES=1` en el esquema. No se activan
como recuperación de un error de red. Los tests de UI existentes los seleccionan
explícitamente.

### Servicios del cliente compartido

`HttpVvnDataSource` cubre directorio, fraccionamiento, plaza, parque, ficha,
resolución de enlaces, configuración, feed, cupones y blog; también estadísticas
(de negocio, plaza/parque y promociones), lectura/envío de calificaciones y track.
Los resultados de ratings conservan `sum`/`count` nulos cuando el voto ya fue
guardado. Los errores conservan código, estado y Retry-After; no se reintentan
escrituras. Push devuelve `unavailable` localmente y no transmite tokens mientras
el servidor mantenga bloqueada la ruta.

Explorar, ficha, Cupones y Hoy ya consumen HTTP por defecto. Cupones agrupa ofertas
vigentes por negocio según el fraccionamiento de Explorar y permite abrir la ficha,
copiar el código y compartir. Hoy muestra los avisos de toda la zona y las
novedades de los negocios publicadas en las últimas 24 horas. Más permite cambiar
el fraccionamiento y consultar las páginas de ayuda, contacto y privacidad.
`api` en el contenedor es el
punto para conectar esas operaciones. El cliente comparte una identidad por
dispositivo y ambiente mediante `X-Visitor-Id`. Las calificaciones ya la usan
para reconocer el voto anterior; los futuros servicios de fidelidad pueden
leer la misma cabecera. La ficha consulta el voto propio al tocar «Calificar
negocio» y permite corregirlo. El promedio público aparece a partir de tres votos.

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

En la base real **todavía no hay ningún negocio premium**, ni menús, ni fotos, ni
promociones vigentes, ni calificaciones con los 3 votos que exige el umbral, y
**ninguno de los 108 negocios tiene teléfono, sitio web ni Instagram capturado**
(verificado con el service role: el dato no existe, no es que la RLS lo esconda).
Con datos puros, la mitad Pro de la ficha nunca se pinta —incluida la barra de
acción inferior, que es el botón que convierte— y no hay forma de verla ni de
verificarla.

El overlay marca como Pro a 7 negocios reales y les cuelga contenido inventado,
cubriendo a propósito los bordes: una promo que termina en horas, otra mañana,
otra lejos; un aviso del día vigente y otro caducado (que **no** debe aparecer);
una calificación arriba del umbral y otra con 2 votos; teléfonos del patrón
ficticio 555 y un negocio con CTA de sitio web, para ejercitar las dos ramas de
la barra de acción. Solo se aplica en debug. Se borra cuando existan negocios Pro
de verdad.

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

## Lo que falta

| | |
|---|---|
| **API móvil** | Cliente compartido verificado contra staging local. URLs públicas y comprobación visual en ambos sistemas pendientes. |
| **Push** | Bloqueado en cliente y servidor hasta adaptar device_tokens por marca |
| **Caché offline** | SQLDelight detrás de `VvnRepository` |
| **Deep links** | Servicio resolve implementado; registrar enlaces y navegación de cada plataforma pendientes |
| **Escrituras** | Servicios implementados; conectar eventos y controles de UI pendientes |
| **Blog, onboarding** | Fuera de alcance |

Las apps registran `app_open` y `tab_select` en `/track`. Las aperturas de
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

Hallazgos de portar las reglas. Ninguno bloquea las apps; todos convienen.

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
