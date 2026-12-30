# Cierres de iteración de las apps VVN

## 2026-12-29 — Varios teléfonos por negocio en Mi negocio (PR #28)

- Decisión del usuario: hasta tres teléfonos por negocio, cada uno con su QR y nombre
  emitidos desde el admin. Se descartó por ahora invitar desde la app.
- Las apps solo cambian un texto al vincular, en iOS y Android: «Este teléfono podrá
  editar la ficha de tu negocio». Las versiones publicadas no necesitan actualizarse.
- Coordinado con [API #27](https://github.com/dcoria7/VVN-Api/pull/27), fusionado y con su migración aplicada en producción, y
  [web #155](https://github.com/dcoria7/ClickLocal-Webapp/pull/155), abierto al cierre. [apps #28](https://github.com/dcoria7/VVN-App/pull/28) también sigue abierto.
- Validación: no se compiló ni se probó en dispositivos en este trabajo.
- Pendiente: vincular dos teléfonos reales al mismo negocio y confirmar que ambos
  editan y validan el Pasaporte; incluir el texto en la próxima versión.

## 2026-12-28 — Botón «Calificar en Google Maps» en fichas Pro (PR #27)

- [PR #27](https://github.com/dcoria7/VVN-App/pull/27), abierto al cierre, coordinado
  con [API #26](https://github.com/dcoria7/VVN-Api/pull/26) y
  [web #153](https://github.com/dcoria7/ClickLocal-Webapp/pull/153), también abiertos.
- Decisiones del usuario: descartar las estrellas de Google y sus APIs; dejar solo
  un botón con enlace, con el diseño de la opción B, y mostrarlo solo en negocios Pro.
- Núcleo: `GoogleReviewLink`, `Venue.googleReviewUrl` y evento `google_review_tap`.
  Vistas nativas: `GoogleReviewButton` en SwiftUI y Compose.
- Falla reportada por el usuario en su iPhone: partes del botón no respondían.
  Causa probable, deducida del código y no reproducida por separado: la foto de
  `PlazaBanner` se desbordaba y recibía los toques. Corregido en `daeaf00` con
  `.allowsHitTesting(false)` en el banner y `.contentShape(.rect)` en el botón. El
  usuario probó varias zonas y confirmó que ahora responde siempre.
- Validación: iOS `VVN-Production` / `ProductionDebug` compilado, firmado e
  instalado como actualización en iPhone DC 16. La API aún no entrega el enlace, así
  que se usó una búsqueda provisional en Google Maps, sin commit y fuera del PR.
  `:shared:testAndroidHostTest`: 211 pruebas, 0 fallas, 1 omitida, sobre `be9bbba` y
  sin el respaldo; `daeaf00` solo cambia Swift. Android `assembleStagingDebug`
  aprobado, según el PR.
- La build de prueba dice 1.0.0 y reemplazó en el iPhone una 1.0.1 que no aparece
  en el repositorio (`project.yml` sigue en 1.0.0). Revisar la versión antes de la
  siguiente entrega a tiendas.
- La Mac llegó a 1.5 GB libres al compilar; no se probó el botón en simulador.
- Pendiente: publicar la API; probar Android, modo oscuro, texto grande y un enlace
  real; merge. Al terminar la revisión, reemplazar la build de prueba del iPhone
  por una sin el enlace provisional.

## 2026-12-08 — Lista de pasaportes de negocios con la portada de Descubre (PR #5)

- Rama `fix/passport-list-design` desde `main`; [PR #5](https://github.com/dcoria7/VVN-App/pull/5).
- La lista «Pasaportes de negocios» dejó de usar filas de texto (iOS) y
  `OutlinedCard` (Android): cada reto reutiliza la portada compacta de la libreta
  de Descubre (`PassportCoverCard` en SwiftUI y Compose), sin duplicar estilos.
- Decisión del usuario (opción A): en retos de negocio la tira muestra `target`
  sellos «Compra N» y marca los primeros `progress`; la lógica vive en el núcleo
  compartido (`PassportChallenge.coverStamps`) con `PassportChallengeTest`.
  La portada de negocio añade el nombre del negocio (`rewardVenue`) bajo el título.
- Regla permanente confirmada por el usuario: todo cambio de iOS se aplica también
  en Android en el mismo trabajo.
- El usuario aprobó un boceto HTML del resultado (no es captura real).
- Validación: sin compilar ni probar todavía (la nube no tiene Xcode ni Android
  SDK). Pendiente: `:shared:allTests`, build Android y `xcodebuild` en la Mac,
  revisión visual en simulador/dispositivo (claro, oscuro, texto grande) y merge.

## 2026-12-08 — Onboarding separado en PR #4

- El PR #3 se mergeó en `main` (`bd0eab0`) con push, Pasaporte, privacidad,
  `store-assets` y documentación. El PR #2 ya había integrado Descubre y
  Mi negocio; la rama local `codex/apps-descubre-cierre-2026-12-01` se borró
  tras confirmar que estaba contenida en `main`.
- El onboarding se aisló en `codex/onboarding-2026-12-07` partiendo de `main`,
  con 22 archivos y +507/−23, para no reenviar lo ya mergeado. Se abrió el
  [PR #4](https://github.com/dcoria7/VVN-App/pull/4) hacia `main`.
- Decisiones confirmadas: `GoogleService-Info.plist` se versiona dentro del
  target iOS por indicación del usuario; los mockups de `generated_images/`
  no son assets de la app y se agregaron a `.gitignore` (el repositorio solo
  ignora configuraciones Firebase por ambiente, no el plist del target).
- Validación ejecutada: `:androidApp:compileStagingDebugKotlin` aprobado;
  `:shared:allTests` aprobado (Android host y simulador iOS);
  `xcodebuild -scheme VVN-Staging -configuration StagingDebug` sobre simulador
  genérico terminó en BUILD SUCCEEDED. Production Android no se compiló porque
  exige la URL local del ambiente. No hubo despliegue ni cambio de API.
- Pendiente: prueba visual e interactiva del onboarding en ambas plataformas,
  capturas, texto grande/modo oscuro, flujo real de permiso (permitir, denegar,
  omitir) e instalación en dispositivo físico; merge del PR #4 y, opcionalmente,
  borrar la rama remota ya mergeada y descartar el stash local con la copia
  anterior.

## 2026-12-07 — Revisión, paso 4: cámara y escáner

- iOS: recuperación de permisos al regresar de Ajustes, pausa al abandonar
  pantalla/app y configuración/inicio/parada en una sola cola serial.
- Errores de cámara con reintento; acceso a Ajustes para permiso denegado;
  bloqueo de lecturas duplicadas o recibidas fuera de la pantalla activa.
- NSCameraUsageDescription explica acceso a Mi negocio y validación de compras
  o canjes de Pasaporte VVN; actualizado también en XcodeGen.
- Android revisado: Mi negocio/Pasaporte usan Google Code Scanner; no se agrega
  permiso CAMERA ni se modifica su flujo.
- Validación: Xcode VVN-Production/ProductionDebug aprobado (12 s, cinco
  advertencias existentes, cero errores); actualización ejecutándose en iPhone
  DC 16. Texto de cámara comprobado en el bundle construido.
- Pendiente prueba física: permiso inicial, denegar → Ajustes → regreso,
  cancelar/reabrir y escaneo real en Mi negocio y Pasaporte. No se alteraron
  permisos del teléfono ni datos de producción para esta validación.


### Observación posterior: cambio de permiso en Ajustes

El usuario reportó un cierre al habilitar cámara y regresar. Xcode registró
`Debug session ended with code 9: Terminated due to signal 9` a las 12:25,
sin excepción ni backtrace de la app. Es compatible con la terminación que
iOS realiza al cambiar permisos de privacidad; SIGKILL por sí solo no identifica
la causa exacta. Referencia de Apple DTS:
https://developer.apple.com/forums/thread/64740
No se modificó código por esta señal. Sigue pendiente confirmar lectura del
escáner tras relanzar y, si vuelve a fallar, obtener el informe del dispositivo.


## 2026-12-07 — Revisión para Apple, analíticos y privacidad

### Corrección posterior: contacto nulo en la API

El usuario reportó el error al tocar «Reclamar este negocio» y confirmó el número
público de VVN `3314050169`. GET `/api/v1/config` de producción devolvió `ok:true`
con `contact.whatsapp:null`. El endpoint lee `NEXT_PUBLIC_ADMIN_WHATSAPP` en su
propio despliegue; el valor de la web no se comparte automáticamente con la API.
Se añadió en SwiftUI/Compose un respaldo al número confirmado, normalizado a
`523314050169`, para reclamar e impulsar presencia, conservando prioridad de
cualquier contacto válido de API. No hubo cambios de entorno ni despliegue API.
Diff y sintaxis Swift aprobados; build completo ProductionDebug en Xcode aprobado
con cinco advertencias. Falta comprobar la conversación desde los botones y
compilar Android; no afirmar validación interactiva por compilar iOS.


### Validación posterior al cierre: instalación solicitada en iPhone

- El usuario pidió compilar en su iPhone. Por terminal CoreDevice y cachés de
  Xcode quedaron bloqueados; se continuó mediante la interfaz nativa de Xcode,
  que reconoció iPhone DC 16 y el esquema VVN-Production.
- Primera compilación detenida por equipo de firma vacío después de XcodeGen.
  Se seleccionó el mismo equipo de la app ya firmada, conservando `com.dc.vvn`.
  No se cambió identidad, no se desinstaló la app ni se revocaron credenciales.
- El build completo encontró un error Swift de concurrencia al llamar a
  VvnRepository desde BusinessWhatsAppButton. Corregido con la importación
  `@preconcurrency` ya usada para VvnKit en otros flujos y eliminado el downcast
  redundante de MobileConfig. Parseo y diff aprobados.
- Framework KMP regenerado correctamente; build completo ProductionDebug para
  dispositivo aprobado en Xcode (cinco advertencias, cero errores). Xcode confirmó
  **Running VVN on iPhone DC 16**. Firma/identificador, ambiente production, URL
  de API, nueve tipos del manifiesto y plist Firebase comprobados en el bundle.
- Actualización instalada y abierta; no se probaron aún los dos botones de
  WhatsApp ni los demás flujos de negocio. Android, archive final y declaraciones
  de tiendas permanecen pendientes. Esta evidencia supera solamente el bloqueo
  previo de compilación iOS. No hubo merge ni cambios remotos de API/web.


Cierre de **apps** solicitado por el usuario. Documenta y entrega el estado local;
no autoriza merge, despliegues, SQL, publicación en tiendas ni cambios remotos de
API/admin. No se han cambiado las declaraciones en consolas.

### Decisiones y cambios

- Conservar «Impulsa tu presencia» y «Reclamar este negocio»; ambos abren WhatsApp
  directamente usando el contacto de `/config`, con alternativa `wa.me` y mensaje
  contextual (incluye el nombre al reclamar). Avisar cuando falla la consulta o
  no hay contacto válido; no inventar un teléfono ni volver a `/planes`.
- Analíticos generales reactivados en iOS/Android por instrucción explícita del
  7 de diciembre: `makeRepository` fija `analyticsEnabled = true` y
  `venueViewsEnabled = true`. Reactiva únicamente eventos ya instrumentados;
  no reconstruye los descartados durante la pausa. La vista de ficha conserva
  deduplicación y equivalencia entre tap/enlace, sin evento extra por link/UTM.
  Aperturas push conservan su consentimiento y cola separados.
- Manifiesto iOS ampliado a nueve tipos: Device ID, User ID, Phone Number,
  Photos or Videos, Other User Content, Purchase History, Search History,
  Product Interaction y Advertising Data. Sin tracking, vinculados a referencias
  técnicas. Device ID incluye marketing por ofertas push. UserDefaults/CA92.1
  se conserva. No se añadieron permisos ni eventos por cambiar el manifiesto.
- `docs/STORE_PRIVACY.md` prepara App Privacy y Data safety, distingue datos
  propios/SDK y explica publicación voluntaria, seudonimización, conservación y
  eliminación. Los manifiestos de SDK no se alteraron; falta informe agregado
  del archive y revisión final de dependencias Android.
- Aviso/condiciones de web preparados en
  `docs/patches/vvn-privacy-terms-2026-12-07.patch` para web/iOS/Android, incluyendo
  Firebase y Google code scanner/ML Kit. La escritura en la raíz web fue rechazada
  por permisos: originales intactos. Aplicar desde una sesión autorizada del
  proyecto web, revisar contra su árbol vigente y publicar. No se creó PR web.
- El usuario pidió no reparar funciones que no estén visibles. El enlace de
  reporte existente en código está desconectado y no se modificó ni se agregó
  un botón. Si se requiere reporte/moderación por políticas de tienda, presentarlo
  como decisión de producto aparte, no como reparación autorizada.

### Entrega y comprobaciones

- [PR #3](https://github.com/dcoria7/VVN-App/pull/3), rama
  `codex/app-review-readiness-2026-12-07`, abierto **en borrador** hacia `main`.
  Estado comprobado: sin merge y sin conflictos. Commit de implementación
  `34fc4caed71a4aec00602a29c0d1ff405acbe4b7`.
- El PR incluye también funciones locales necesarias pendientes de integrar a
  main: notificaciones, Pasaporte, ajustes de Mi negocio, enlaces, iconos y
  compartición de promociones. 99 archivos antes del cierre documental. Se
  preparó en una copia aislada para preservar el árbol e índice originales.
  Se excluyeron configuración local Firebase y fotos generadas; no publicar
  secretos ni capturas/fixtures locales.
- Comprobaciones propias: `git diff --check`, `plutil -lint` del manifiesto,
  integridad de tipos declarados, parseo Swift de los archivos de WhatsApp/Más/
  detalle y generación del proyecto con XcodeGen. Parche web: `git apply --check`,
  lint de ambos TSX y renderizado React aislado de contenido. La ampliación final
  de texto de SDK pasó de nuevo apply-check y lint de privacidad.
- No equivalen a compilación completa ni prueba funcional. Los intentos Gradle
  de compilación Android y pruebas de analíticos quedaron bloqueados al escribir
  el lock de caché; el typecheck Swift por el sandbox del servidor de macros.
  CoreSimulator no estuvo disponible. No se ejecutaron nuevos tests en dispositivo
  ni archive final; las evidencias anteriores conservan su fecha y alcance.

### Pendientes al retomar

1. Compilar y probar por separado iOS/Android: ambos accesos a WhatsApp,
   contacto ausente/error, alternativa sin app, consentimientos push y métricas
   generales reales con las nuevas builds. No borrar vínculos al actualizar.
2. Resolver el riesgo de contratación externa/Pro de App Review. El usuario
   conserva Pro y QR; cambiar el destino a WhatsApp no prueba cumplimiento.
3. Revisar/corregir el retorno del escáner desde Ajustes y ampliar la explicación
   de cámara para Mi negocio/Pasaporte. Hallazgos estáticos, no corregidos aquí.
4. Aplicar/publicar textos web; archive firmado, Privacy Report agregado, AAB
   final, SDK/16 KB y formularios de privacidad de ambas tiendas. El punto 2 de
   privacidad sigue pendiente de estas acciones, aunque manifiesto y textos estén
   preparados. Las consolas no se han consultado ni modificado.
5. Repetir acceso de App Review con QR nuevo e instrucciones reproducibles. El
   flujo ya tiene evidencia anterior de vinculación/guardado en iPhone; este
   cierre no la repite ni acredita la build final.


## 2026-12-02 — Búsqueda, visores y preparación para tiendas

- En iOS y Android, Explorar usa el índice opcional de negocios y parques del
  detalle del fraccionamiento. Filtra localmente y admite respuestas anteriores.
  Se agregaron pruebas del núcleo para filtrar parques sin otra petición y
  buscar por referencia con el índice ausente.
- Visores nativos: zoom, gestos de cierre, cambio horizontal continuo de fotos
  y aro gris persistido por publicación vista. Más presenta la versión del
  build y el aviso de privacidad debajo de Preguntas frecuentes.
- iOS fija `com.dc.vvn` en XcodeGen y empaqueta `PrivacyInfo.xcprivacy`.
  `UserDefaults` declara `CA92.1` por selección del fraccionamiento, contexto
  local de enlaces y migración al llavero del identificador anterior de votos.
  Comentarios y documentación interna del código traducidos al inglés.
- Evidencia: compilaciones parciales del ajuste de Más para ambas plataformas;
  sintaxis Swift, plist, recursos generados por XcodeGen y `git diff --check`
  aprobados. El APK de producción debug del 1 de diciembre es un artefacto
  local. La verificación de gestos, accesibilidad y transiciones del PR sigue
  pendiente en cada plataforma. Los intentos completos de distribución quedaron
  bloqueados por permisos de Gradle.
- [PR #2](https://github.com/dcoria7/VVN-App/pull/2) abierto hacia `main` al
  cierre, con commit remoto `65b1298`. La referencia local quedó sin sincronizar
  por permisos de `.git`. El cierre documenta la entrega, sin despliegues ni
  cambios de datos de producción.
- Distribución pendiente: archive iOS firmado, AAB Android firmado y chequeo
  de 16 KB, verificar enlaces de privacidad y completar las declaraciones de
  tienda. Confirmar si Play Console exige prueba cerrada. Definir e implementar
  acceso de revisión por QR para Mi negocio. Los analíticos móviles siguen
  pausados.

## 2026-12-01 — Cierre de apps: Descubre, cards y Mi negocio

Cierre solicitado explícitamente por el usuario, con reglas de negocio en el
contexto y publicación de una nueva rama de las apps. Contexto de entrada:
[CURRENT_CONTEXT.md](CURRENT_CONTEXT.md); detalle en
[PRODUCT_RULES.md](PRODUCT_RULES.md). AGENTS.md indica leer ambos y este registro.

### Decisiones vigentes

- Mantener iOS/Android alineados, UI nativa y API independiente como fuente de
  datos. No Supabase directo, recuperación con datos ficticios ni analíticos
  móviles: siguen pausados, sin cola diferida y sin reactivación automática.
- Descubre compacto: sin localización/fecha/título del encabezado ni rótulo de
  patrocinados; cargas con skeletons. Títulos y carruseles con separación uniforme.
  Nueve secciones con orden/ocultación remotos; filas legadas completas de ocho
  conservan su orden y agregan emprendedores. Paginación no mueve el layout.
- Patrocinados con imagen protagonista, título de una línea y sin “Ver más”.
  Sheet nativo con imagen completa, `body` y CTA; nuevo evento
  `sponsored_detail_open` con campaña, separado de impresión/clic, sujeto a pausa.
- Zona emprendedores exclusiva de Descubre: registros propios, admin y orden
  independientes. Foto 4:3 del tamaño de venues y nombre/descripcion debajo,
  según referencia del usuario. Sheet de información/contactos, nunca ficha de
  venue ni publicación en Explorar. No inventar texto comercial o metadatos.
- Promociones: fondo original del tema; título 22, precio 20, descripción menor,
  nombre del negocio ampliado. Sin flecha, divisor ni CTA de texto. Conservar
  título separado y contenido real, evitar duplicaciones. Card compacta con
  altura consistente al deslizar, incluso si falta precio o descripción.
- Oferta en venues sobre la píldora inferior de plaza; plaza usa una línea con
  puntos suspensivos si no cabe. No recuperar la referencia debajo de la plaza.
- Mi negocio: cabecera, tarjetas por sección y presentación neutra también en
  formularios. Sin texto verde; errores/destructivas rojos, acciones primarias
  neutras con contraste. Conservar permisos Pro, QR privado, vínculo por
  dispositivo, borradores, validaciones y guardado explícito.
- Más sin selector de fraccionamiento. Explorar conserva selección y persistencia.
  Se mantienen Mi negocio, ayuda, contacto y privacidad.

### Evidencia y alcance real

- Builds finales ProductionDebug para iPhone y Android aprobados; ambas apps
  instaladas y abiertas en iPhone/emulador Android conservando datos y ambiente
  de producción. Estos resultados se obtuvieron durante el trabajo, no mediante
  una recompilación documental al cerrar.
- XCTest `testOfertasCarruselSinRecorte` aprobado con API local aislada: cards
  cortas/largas, campos ausentes, altura compacta y mismo tamaño tras deslizar.
  Capturas revisadas en `artifacts/offers-redesign/balanced-type/`.
- XCTest de emprendedores aprobado tras añadir textos: ancho, altura con pie,
  apertura/cierre del sheet, contactos presentes y exclusión de Explorar.
  Capturas en `artifacts/entrepreneurs/reference-design/`.
- XCTest `testMasSinSelectorYAccesoMiNegocio` aprobado y captura revisada: Más
  sin selector y acceso no vinculado a Mi negocio con presentación neutra.
  `artifacts/owner-neutral/`. No se abrió el escáner ni se vincularon dispositivos
  de prueba. Dashboard/formularios con acceso real requieren revisión del usuario.
- Último reporte compartido disponible: 187 pruebas, 186 aprobadas y una integración
  opcional omitida, cero fallas. No se reejecutó esa suite por el cierre.
- La integración inicial de emprendedores incluyó revisión Android con datos
  locales de solo lectura y compilación de ambas plataformas. Últimos ajustes
  de tipografía/propietario Android compilados e instalados; no atribuirles una
  revisión visual completa, pues UiAutomator tuvo errores de arranque/raíz nula.
- API/admin son proyectos separados: evidencia anterior de integración de
  emprendedores de 200 pruebas API y 54 pruebas relacionadas del admin, tipos y
  lint aprobados. No se repiten ni certifican despliegues de esos repositorios
  mediante este commit de apps.

### Incidente de API y estado de publicación

El 30 de noviembre se confirmó `/descubre` 500 por ausencia de
`vvn_discover_layout.hidden_sections`; también faltaba `body` en la inspección
de entonces. El cierre del 1 de diciembre volvió a consultar la API pública:
200/`ok:true`, nueve secciones, `hidden_sections` y contenido en destacados,
patrocinados y emprendedores. El error previo es histórico. Este cierre no
aplicó SQL, no desplegó la reparación ni verificó todo el historial del esquema.

Antes de cambios de base, conciliar migraciones y esquema real. Conservar la
validación de nueve IDs y no ejecutar a ciegas la migración antigua de visibilidad
de ocho. La respuesta 200 por sí sola no acredita la migración de `body` ni los
eventos nuevos. Revisar los contratos canónicos en API/admin y publicarlos en
orden compatible. No ejecutar ambas copias de una migración como si fueran dos.

### Git y pendientes

- Rama de cierre: `codex/apps-descubre-cierre-2026-12-01`, repositorio `dcoria7/VVN-App`.
  Se enlazó el remoto y se recuperó el índice desde main sin descartar los archivos
  locales; no había historial/índice local de trabajo. Se excluyeron builds de
  dispositivo, capturas, JSON capturados y configuración local del commit.
- Pendientes: revisión manual en el iPhone, dashboard/formularios de propietario
  con vínculo real, cobertura visual completa Android, distribución en tiendas,
  asociación de dominios/deep links, reporte por campaña y decisión explícita
  sobre reactivar analíticos. No guardar sesiones ni tokens en documentación.
- Este cierre autoriza rama/commit/push de las apps, sin merge de main, despliegues
  de API/admin, migraciones, mensajes a terceros ni cambios de datos de producción.


## 2026-11-30 — Cierre coordinado de visibilidad y PR web #120

Orden y ocultación se guardan juntos por marca; el registro actual tiene nueve
secciones, con compatibilidad de lectura para filas completas de ocho. Ocultar
conserva contenido/posición; Descartar recupera ambos valores y Restablecer
prepara orden inicial/todas visibles, sin aplicar hasta guardar. Apps filtran
antes de renderizar; recarga actualiza, error/paginación conservan configuración.
Patrocinados usan `body` en hoja nativa; emprendedores son registros exclusivos
de Descubre, independientes de venues/Explorar. No reactivar analíticos móviles.

Web: commit `bf8fade`, [PR #120](https://github.com/dcoria7/ClickLocal-Webapp/pull/120)
abierto al cierre, sin fusionar. No contiene los proyectos independientes de
API/apps. Última revisión web: 54 pruebas relacionadas, tipos, lint y diff
aprobados. Suite anterior 271 aprobadas/dos fallas conocidas del PDF; build web
compila código/tipos pero queda bloqueado al recopilar páginas por configuración
local de servidor Supabase. No atribuir ese bloqueo al contrato móvil.

SQL de layout corregido para comparar el array original completo antes/después
de visibilidad, sin cantidad fija. La reejecución posterior en staging no se
completó porque expiró la confirmación. Evidencia propia anterior de visibilidad:
staging con rollback; API 195 pruebas y build local; núcleo 183 aprobadas/una
omitida, compilación Android y núcleo iOS simulador. Los informes adicionales
de patrocinados/emprendedores permanecen en sus entradas de origen y no se
vuelven a certificar en este cierre.

Pendientes: repetir SQL corregido sobre esquema completo en staging; verificar
historial de migraciones del destino; migraciones pendientes una sola vez,
API compatible 8/9 y nuevos campos, luego admin y actualizaciones móviles.
No guardar nueve contra API estricta de ocho ni asumir invalidación inmediata
de su caché desde admin (hasta 60 s). Este cierre modifica documentación local:
sin SQL, datos, nuevos tests funcionales, instalaciones, despliegues ni merges.


## 2026-11-29 — Orden configurable de Descubre desde el admin

Cierre coordinado con API y admin. Reglas vigentes en
[PRODUCT_RULES.md](PRODUCT_RULES.md), contrato en
`../VVN-API/specs/DISCOVER.md` desde la raíz de apps, y panel en
`../ClickLocalWebApp/docs/descubre-admin.md`.

- Descubre tiene ocho secciones reordenables por marca, comunes a ambos
  fraccionamientos e iOS/Android; el encabezado permanece fijo. Orden inicial:
  historias, destacados, ofertas, patrocinados, comunidad, publicaciones, planes
  de fin de semana y pasaporte. No altera contenido ni orden de cards.
- `/admin/descubre` guarda el orden completo; `/descubre` lo entrega mediante
  `section_order`. KMP normaliza duplicados/IDs desconocidos y añade conocidos
  faltantes. API anterior sin campo conserva el orden inicial.
- SwiftUI y Compose renderizan ese mismo orden con IDs estables. Un fallo de
  recarga conserva el último orden en memoria y paginar cards no cambia la
  disposición a mitad de la visita. Carga/error/paginación del feed acompañan
  historias. Destacados/patrocinados vacíos se omiten sin espacio reservado;
  las demás secciones conservan los estados actuales.
- Archivos: `DiscoverPayload.kt`, `DiscoverSections.kt`, `DiscoveryState.kt`,
  `DiscoveryViewModelTest.kt`, `TodayView.swift` y `TodayScreen.kt`.
- Validación de esta tarea: 177 pruebas JVM aprobadas y una integración opcional
  omitida; compilación Android staging e iOS simulador aprobadas. La cifra 334
  incluía reportes anteriores (156 pruebas iOS) y se corrigió: no se ejecutaron
  esas pruebas iOS ni una revisión visual nativa del orden personalizado aquí.
- API: 188 pruebas unitarias, build y tipos; smoke 145 comprobaciones HTTP,
  43 de aislamiento y 60 de fallas/recuperación. Admin: 24 pruebas relacionadas,
  tipos/lint/build y navegador para guardar, recargar, restablecer y descartar con
  backend ficticio en memoria. SQL de restricciones/RLS aprobado con rollback en
  staging; cero configuraciones sintéticas persistidas.

Código implementado localmente. La migración de layout
`20261129234329_discover_section_order.sql` está aplicada solo en `vvn-pruebas`;
producción no se modificó. El archivo entregado al usuario no acredita ejecución.
Faltan revisión visual nativa del orden personalizado, migración antes de API,
despliegue de API/admin y distribución inicial de ambas apps. No se instaló esta
versión en el iPhone ni se publicó durante esta tarea. Después de la actualización
inicial, reordenar no requiere nuevas versiones: se aplica al recargar y renovar
la caché de hasta 60 s.

La memoria vigente ya registra los swimlanes anteriores integrados y publicados
el 27 de noviembre; los pendientes del cierre histórico de abajo no describen el
estado actual. Este cierre no reactiva analíticos, no publica producción y no
repite pruebas funcionales ni acredita cambios de otras tareas.

## 2026-11-27 — Descubre, API y administración de swimlanes

Cierre solicitado con “travesura terminada” para apps, API y web. Las reglas
vigentes están en [PRODUCT_RULES.md](PRODUCT_RULES.md); esta entrada conserva
alcance, evidencia y pendientes del trabajo, sin afirmar despliegues no hechos.

### Apps iOS y Android

- Descubre como primer tab con Home; Explorar y Más completan la navegación.
  Cupones se abre desde las ofertas, no como tab separado.
- Logo oficial a la izquierda, selector de fraccionamiento visible debajo del
  buscador en Explorar, colores de badges alineados con web y cards 4:3 sin nombre
  visible. El segmento inactivo usa el fondo normal de la pantalla.
- Descubre sin buscador y con encabezado plano. Historias de fotos vigentes 24 h,
  reproducción de 8 s y acceso a negocio; sin título ni lista duplicada de novedades.
- Blog en carrusel compacto: portada, categoría y título de dos líneas; sin
  extractos. Lectura nativa completa desde VVN-API, incluyendo nombres resueltos
  de referencias a negocios.
- Planes de fin de semana separados del blog, actualmente con estado vacío.
  Pasaporte VVN permanece como placeholder, sin progreso ni recompensas ficticias.
- Archivos principales: `TodayView.swift`, `TodayStories.swift`, `ExploreView.swift`,
  `Common/Badges.swift`, sus equivalentes Compose y los ViewModels compartidos de
  Today/Explore. El nombre interno Today/Hoy no obliga a renombrar APIs ni rutas.

### Flujos acordados entre proyectos

1. El admin selecciona negocios o prepara una campaña, ordena, define vigencia y
   decide su activación. Featured y patrocinados se administran por separado.
2. `/api/v1/descubre` publica contenido activo y vigente de la marca y devuelve
   `visible`, `items`, `next_cursor` y `total` para cada swimlane.
3. La futura integración nativa omite el swimlane completo si `visible:false`.
   Destacados irá después de historias; patrocinados después de promociones.
4. La futura integración registra impresiones al mostrarse la card, aperturas
   desde destacados y clics desde campañas; descargar JSON no cuenta como vista.

### Evidencia obtenida

- Apps: builds de iOS y Android aprobados, 145 pruebas del núcleo aprobadas y una
  integración omitida. XCTest verificó secciones compactas, lector y placeholders;
  Android se revisó con ADB y capturas, incluido el gesto horizontal.
- API: 161 pruebas unitarias, build y tipos aprobados; contrato HTTP de 144
  comprobaciones, 43 de aislamiento y 58 de fallas/recuperación. Verificación
  real en staging de RLS, referencias, métricas, listas ocultas y ETag/304.
- Admin: 15 pruebas nuevas, tipos, lint de archivos afectados y build aprobados;
  prueba en navegador con datos solo en memoria y revisión móvil a 390 px.
- Suite general web: 216 aprobadas y dos fallas previas de paginación del PDF,
  reproducidas de forma aislada. Los archivos del PDF no se modificaron aquí.
- Son resultados registrados durante esta iteración. No se repitieron pruebas
  funcionales por este cierre documental ni se validaron cambios de otros trabajos.

### Pendientes explícitos

- Confirmar/aplicar una sola vez en producción la migración de swimlanes y
  desplegar API y admin. La última aplicación comprobada fue en `vvn-pruebas`.
- Conectar destacados y patrocinados en iOS y Android e instrumentar sus métricas.
- Definir una agenda de planes con fechas estructuradas y el producto Pasaporte.
- Asociación del dominio y pruebas de universal links/deep links: aplazadas.
- Resolver las dos fallas previas del PDF en su propia iteración.

### Referencias de las otras raíces

- API: `../VVN-API/specs/DISCOVER.md` y `../VVN-API/specs/ITERATIONS.md` desde la
  raíz del proyecto apps.
- Web/admin: `../ClickLocalWebApp/docs/descubre-admin.md` y bitácora de CLAUDE.md.
- La migración canónica está en el proyecto web. Su copia en API es el mismo SQL:
  no ejecutar ambas copias como si fueran migraciones independientes.
