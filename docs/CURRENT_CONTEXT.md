# Contexto vigente de las apps VVN

Actualizado: 30 de diciembre de 2026 (Android QR, UI e identificador), America/Mexico_City. Leer primero al retomar,
junto con [AGENTS.md](../AGENTS.md), [PRODUCT_RULES.md](PRODUCT_RULES.md) y
[ITERATION_LOG.md](ITERATION_LOG.md). Este resumen expresa las decisiones
vigentes; las evidencias antiguas conservan su fecha y alcance.

## Calificar en Google Maps — 28 de diciembre

Botón en la ficha de negocios Pro, dentro de Calificación, en iOS y Android. En
[PR #27](https://github.com/dcoria7/VVN-App/pull/27), abierto; no está en
`main` ni publicado. Orden: publicar [API #26](https://github.com/dcoria7/VVN-Api/pull/26),
que entrega `google_review_url`, y luego las apps. El enlace y el interruptor se
capturan en el admin con [web #153](https://github.com/dcoria7/ClickLocal-Webapp/pull/153).
Mientras la API no entregue el enlace, el botón no aparece. Probado en iPhone;
falta Android. Reglas y pendientes en [PRODUCT_RULES.md](PRODUCT_RULES.md).

## Onboarding — implementación local del 7 de diciembre

Cuatro pasos nativos: negocios → novedades → notificaciones → Pasaporte.
Fotos reales de Dany Pizza/Bubbles Pets y libreta basada en el papel existente.
Permiso al llegar al paso 3; si Omitir salta ese paso, petición en Descubre.
Sin repetir una negativa; al conceder se habilita medición de aperturas según
la decisión del 8 de diciembre. Preferencia local
para no repetir el onboarding y enlaces pendientes conservados. Detalles y
validaciones en PRODUCT_RULES.md. Entrega en
[PR #4](https://github.com/dcoria7/VVN-App/pull/4), abierto desde `main` después
de mergear el PR #3. Builds integrados aprobados el 8 de diciembre (Android
staging, simulador iOS) y pruebas compartidas en verde. Falta prueba visual e
interactiva en ambas plataformas y en dispositivo físico; no se instaló ni
publicó esta implementación.

**Android, 30 de diciembre:** el APK ProductionDebug se pudo compilar sin
`androidApp/src/production/google-services.json`. Sin ese archivo Firebase no
se inicializa, `push.available` es falso y el onboarding omite la solicitud de
notificaciones. El usuario agregó el JSON local para `com.dc.vvn`; se comprobó
que coincide con la app Android y el proyecto Firebase iOS de producción,
y Git lo ignora. Se agregó una
validación de build también para ProductionDebug, además de Release, para no
repetir una instalación sin push. Pendiente recompilar e instalar, y comprobar el
permiso y una entrega real en el dispositivo. No registrar el JSON en Git.

**Identificador Android, 30 de diciembre:** `applicationId` de producción es
`com.dc.vvn` y staging `com.dc.vvn.staging`, alineados con los bundle IDs de
iOS. El namespace Kotlin `com.clicklocal.vvn` sigue siendo interno. El nuevo
ID se instala como otra app frente a `com.clicklocal.vvn`: datos locales,
consentimientos y vinculación de Mi negocio no migran automáticamente. Firebase
debe registrar las dos apps Android nuevas y entregar JSON que coincidan con
cada ID. [Web PR #157](https://github.com/dcoria7/ClickLocal-Webapp/pull/157)
abierto: añade `com.dc.vvn` al `assetlinks.json` de www con la huella debug
local verificada, conserva el paquete anterior y prueba ambas entradas. No se
ha fusionado ni desplegado; después toca verificar en Android. Antes de
distribuir por Play, sumar la huella de Play App Signing. Nada de esto implica
publicación.

## Ajustes Android del 30 de diciembre

- Mi negocio y Pasaporte abren una cámara dentro de la app para leer un QR
  mostrado en otra pantalla. CameraX + ML Kit incluido en el APK sustituyen el
  Google Code Scanner que dependía de un módulo descargado por Play Services.
  Permiso de cámara al abrir, nueva comprobación al volver de Ajustes y cierre
  de recursos al salir. No se modifican el QR, su vigencia ni el canje en API.
- Formularios de Mi negocio: grupo de opciones con selección única y filas
  enteras accesibles; interruptores y casillas operables desde toda la fila;
  horas con selector Material 3 de 24 h y persistencia `HH:mm`. En la
  configuración de Pasaporte, fecha con calendario nativo y persistencia ISO
  `AAAA-MM-DD`. Conservar límites, validadores y contrato de guardado existentes.
- El usuario compiló `assembleProductionDebug` con éxito en 46 s antes del
  cambio de `applicationId` y la validación de Firebase para Debug. Esta build
  anterior no acredita el código nuevo, la instalación, el permiso ni lectura
  de QR. El JSON correcto de `com.dc.vvn` está disponible localmente; recompilar,
  instalar y probar en
  Android físico. El nuevo paquete no actualiza la instalación anterior.

## Primera versión para tiendas

- **Contacto de WhatsApp, corrección del 7 de diciembre:** el usuario reportó
  fallo real en «Reclamar este negocio». GET de producción `/config` devolvió
  `ok:true` y `contact.whatsapp:null`; la API lee su propia variable
  `NEXT_PUBLIC_ADMIN_WHATSAPP`, independiente de la web. El usuario confirmó el
  contacto público `3314050169`: ambos botones en SwiftUI/Compose usan ese número
  como respaldo si falta un contacto válido de API, normalizado a `523314050169`.
  Una API con contacto válido sigue teniendo prioridad. Sustituye la regla
  anterior de fallar cuando falta el número: el respaldo está autorizado, no
  inventado. No se modificó ni desplegó la API. Build iOS completo aprobado;
  validación de interacción WhatsApp y compilación Android pendientes.

- **Validación posterior del 7 de diciembre, iOS:** compilación completa
  `VVN-Production` / `ProductionDebug` aprobada en Xcode, firmada con el mismo
  equipo de la app existente y ejecutándose en el iPhone DC 16 (confirmado por
  Xcode). Se instaló como actualización, sin desinstalar. Bundle `com.dc.vvn`,
  ambiente production y API `https://api.vivevallenorte.com/api/v1` comprobados;
  manifiesto de nueve tipos y configuración Firebase presentes en el bundle.
  Se restauró únicamente el equipo de firma local tras regenerar XcodeGen y
  se corrigió BusinessWhatsAppButton con `@preconcurrency import VvnKit`, siguiendo
  el patrón de interoperabilidad existente, retirando un downcast innecesario.
  La compilación terminó con cinco advertencias, sin errores. Esta evidencia
  supera el bloqueo previo de compilación iOS, no valida Android ni acredita
  prueba interactiva de botones, consentimiento, QR o todos los flujos. No es
  archive de distribución ni Privacy Report agregado. La firma del proyecto
  generado es configuración local: revisarla después de regenerar XcodeGen.

- **Cierre de apps del 7 de diciembre:** [PR #3](https://github.com/dcoria7/VVN-App/pull/3)
  abierto en borrador, sin merge ni conflictos al comprobarlo. Rama
  `codex/app-review-readiness-2026-12-07`, implementación `34fc4ca` preparada en
  una copia aislada; el árbol original conserva los cambios locales. Incluye la
  versión local pendiente con push/Pasaporte y los ajustes de esta revisión.
  [Evidencia y pendientes del cierre](ITERATION_LOG.md). Sin nuevos builds finales,
  instalaciones, SQL, cambios de consolas ni publicación web por este cierre.
- **Alcance de revisión:** no reparar código de reporte que no sea visible ni
  añadir un botón sin decisión de producto. El usuario mantiene los botones
  comerciales y el acceso Pro/QR. Riesgo de contratación externa pendiente;
  WhatsApp no lo resuelve por sí solo. Paso 4 ajustado: el escáner reevalúa permisos al volver de Ajustes, pausa
  la captura al salir y serializa configuración/inicio/parada. El permiso de
  cámara explica Mi negocio y validaciones/canjes de Pasaporte. Pendiente
  prueba física de denegar → Ajustes → regresar y lectura real de QR.

- **7 de diciembre, privacidad y términos:** el usuario autorizó actualizar las
  páginas públicas de VVN para web/iOS/Android y analíticos generales reactivados.
  La escritura en la raíz web fue rechazada por los permisos de esta sesión;
  los originales no cambiaron. Parche completo en
  `docs/patches/vvn-privacy-terms-2026-12-07.patch`, preparado contra el árbol local
  actual, preservando los cambios previos de privacidad. Incluye dos páginas VVN
  y nota en CLAUDE.md; no toca las páginas históricas de ClickLocal. `git apply
  --check`, lint de ambos TSX y renderizado React aislado del contenido aprobados.
  Falta aplicar desde la raíz web autorizada, validar en el proyecto y publicar.
  El manifiesto iOS se actualizó localmente con identificadores de dispositivo y
  usuario, teléfono, fotos, contenido aportado, historial de compra, búsquedas,
  interacciones y datos de anuncios. Sin tracking; identificadores incluyen la
  finalidad de marketing por ofertas push. Se conserva UserDefaults/CA92.1.
  `plutil -lint` y diff aprobados; no se ha generado un archive nuevo ni informe
  agregado. Respuestas preparadas en [STORE_PRIVACY.md](STORE_PRIVACY.md), con
  distinción entre recogida propia y de SDK, y pendientes de clasificación final
  de Android. El parche web incluye además el tratamiento técnico de Firebase
  y Google code scanner/ML Kit; apply-check y lint de privacidad aprobados.
  App Store Connect y Play Console no se han consultado ni modificado; falta
  completar formularios con las builds finales. No se modificaron datos remotos.

- **7 de diciembre, destinos comerciales:** el usuario confirmó conservar
  «Impulsa tu presencia» y «Reclamar este negocio», abriendo WhatsApp directamente
  en lugar de `/planes`. Cambio local en SwiftUI y Compose con el contacto público
  de `/config`, mensaje contextual y alternativa `wa.me` sin WhatsApp instalado.
  No cambia Pro ni el acceso QR y no resuelve por sí mismo el riesgo de pagos de
  App Review. Sintaxis Swift y diff comprobados; compilación Android bloqueada por
  permisos de caché Gradle y comprobación de tipos iOS por sandbox del servidor
  de macros SwiftUI. Falta compilar y probar aperturas en cada plataforma.

- **Actualización del 6 de diciembre:** PR API #12 y web #125 fusionados, comprobado
  al iniciar las pruebas. El usuario confirmó recepción real en TestFlight con
  app abierta, segundo plano y cerrada, y apertura de VVN al tocar. Supera el
  diagnóstico histórico de 404 de abajo; no valida Android.
- **Aperturas de push:** el usuario autorizó este analítico y
  eligió detalle seudónimo básico, sin modelo ni sistema. Implementación local
  preparada con ajuste separado en Más → Privacidad y datos. Al activar
  notificaciones se elige recibir con medición o solo recibir; sin elección
  explícita, la medición permanece apagada; los demás analíticos, excepto vistas de ficha,
  se reactivaron el 7 de diciembre por solicitud del usuario. [Contrato y validación](PUSH_OPEN_ANALYTICS.md). Requiere
  migración adicional y nuevas versiones de ambas apps; no hay prueba de apertura
  atribuida real todavía.

- Preparar la versión con las funciones existentes, conservar Mi negocio y su
  acceso por QR para App Review, e integrar **notificaciones push** para la
  primera versión. La implementación local usa FCM en SwiftUI y Compose, con
  consentimiento en Más. API y admin tienen integración local preparada en sus repositorios. Consultar
  [configuración y validación](NOTIFICACIONES_FIREBASE.md). Pendientes la migración
  por marca, credenciales por ambiente, compilaciones y entrega real.
- **Notificaciones en producción, verificación del 5 de diciembre:** el admin
  general y VVN-API responden. El panel `/admin/notificaciones` y el endpoint
  `/api/v1/admin/push` devuelven HTTP 404. Integrar ambos parches, aplicar la
  migración de suscripciones y campañas, configurar Firebase y el secreto de
  enlace entre el admin y VVN-API, y desplegar primero la API y luego el admin.
  Queda pendiente el primer envío de control desde el panel.
- **Integración local del admin, 5 de diciembre:** panel con creación, revisión,
  confirmación, selector iOS/Android y últimos 20 envíos; API con FCM HTTP v1,
  consentimiento y reserva idempotente por campaña. Una migración canónica
  `VVN-API/supabase/migrations/20261204190000_vvn_push.sql`, aún sin aplicar
  remotamente en esta tarea. El usuario confirmó Firebase, apps y certificados;
  falta verificar las credenciales de envío de servidor y el enlace privado
  admin–API al publicar. Guía en `../ClickLocalWebApp/docs/notificaciones-admin.md`.
  Pruebas locales no acreditan despliegue ni recepción en teléfonos.
- En Más, la versión se integra en Acerca de VVN y privacidad/condiciones se
  agrupan en Información y confianza (reorganización local del 6 de diciembre).
  iOS usa `com.dc.vvn` e incluye
  `PrivacyInfo.xcprivacy`. Los analíticos generales están reactivados; push conserva consentimiento separado.
- Pasaporte VVN conserva su entrada en Mi negocio. No se acordó que el piloto
  bloquee la primera versión. El check-in se retoma después de Pasaporte.
- Para el envío faltan el archive firmado de iOS, la prueba de la build final
  en iPhone y el AAB firmado y la validación de Android. Completar las fichas
  y declaraciones de tienda. En las notas de App Review, incluir la URL
  privada del generador y la ruta **Más → Mi negocio → Escanear QR de acceso**.
  El revisor abre el enlace en otra pantalla, genera un QR nuevo y escanea.
- **29 de diciembre, Android QR (cambio local pendiente de compilar):** el
  escáner de Mi negocio y el del Pasaporte muestran la cámara dentro de la app
  mediante CameraX y leen QR con ML Kit incluido en el APK. Se retiró el
  Google Code Scanner que exigía descargar un módulo de Play Services. El QR
  se muestra en la Mac u otra pantalla; Android pide permiso de cámara al
  abrir el escáner y vuelve a comprobarlo al regresar de Ajustes. Falta
  compilar, instalar y probar lectura real en el teléfono conectado. Esta
  sesión no pudo ejecutar Gradle ni ADB por restricciones del entorno.

## Alcance y fuentes de verdad

- iOS en SwiftUI, Android en Jetpack Compose y núcleo Kotlin Multiplatform.
  Aplicar los cambios de producto en ambas apps con controles nativos y las
  skills de plataforma indicadas en AGENTS.md. Probar cada plataforma por separado.
- Datos dinámicos exclusivamente mediante VVN-API. Producción:
  `https://api.vivevallenorte.com/api/v1`. Nunca Supabase directo desde las apps.
  Admin y API son repositorios independientes; no incluir sus cambios en este repo.
- Separar staging y producción, validar el ambiente y no usar fixtures como
  recuperación silenciosa ante errores. JSON capturados y overlays sintéticos
  son herramientas locales de prueba, no contenido para publicar.
- Conservar identificador, firma y datos al instalar sobre el iPhone existente:
  bundle de producción `com.dc.vvn`, declarado en `iosApp/project.yml`.
  No borrar la vinculación del propietario.
- **Analíticos móviles generales reactivados el 7 de diciembre de 2026**, por
  solicitud explícita del usuario en iOS y Android. La fábrica común
  `makeRepository` usa `analyticsEnabled = true, venueViewsEnabled = true`:
  vuelve a habilitar los eventos ya instrumentados de apertura de app, tabs,
  búsquedas, contactos, delivery, promociones, destacados y patrocinados. No se
  reconstruyen eventos descartados durante la pausa ni se añaden eventos nuevos.
  Vistas de ficha conservan deduplicación y mismo conteo desde tap o enlace;
  resolver el enlace no envía un evento adicional. Push conserva consentimiento
  y cola separados. El cambio requiere nuevas builds de las apps; no acredita
  instalación o envío real. Actualización del aviso de privacidad y declaraciones
  de tiendas sigue pendiente dentro de la revisión para Apple.
  Validación del ajuste de vistas: cinco pruebas seleccionadas aprobadas y
  builds ProductionDebug Android/iOS compiladas y firmas verificadas. Actualización
  instalada en iPhone DC16 sin desinstalar. Prueba real: el usuario abrió Súper
  Cantera por enlace; producción registró `venue_view` con plataforma `ios` el
  6 de diciembre a las 23:41:54 CDMX. No hubo evento adicional por link en sus
  eventos recientes. Android físico pendiente por falta de dispositivo conectado.

## Navegación y diseño

- Iconos de instalación actualizados con los archivos del usuario del 2 de
  diciembre: imagen de iOS en `AppIcon.appiconset` y paquete Android por
  densidad con composición adaptativa normal/redonda. Recurso de Google Play
  en `store-assets/android/VVN-GooglePlay.png`. No confundir integración local
  con instalación en dispositivos ni publicación en tiendas. Validación de
  recursos aprobada: catálogo iOS con `actool` y
  `:androidApp:processProductionDebugResources`; revisión en launcher pendiente.
- Tabs: Descubre, Explorar, Más. Cupones se abre desde “Ver todas” en ofertas.
- Explorar conserva buscador y selector Capital Norte / Valle Imperial,
  persistencia de selección y separación entre respuestas de cada zona.
- Explorar filtra localmente al escribir. Consume `search_index.venues` y
  `search_index.parques` del detalle de fraccionamiento. Si falta una entrada,
  usa campos públicos de esa entidad. Parques se filtra en su propio chip.
- Más agrupa Notificaciones, Para tu negocio, Acerca de VVN, Estamos para ayudarte
  e Información y confianza. Sin flechas en filas web/ayuda/legal; se conserva el
  acceso de propietario, los consentimientos existentes y el contacto de API.
  La versión real va en Acerca de VVN. El selector sigue en Explorar.
  Reorganización local del 6 de diciembre: APK Android y build iOS ProductionDebug
  para simulador aprobados. Build iOS ProductionDebug de producción firmada,
  instalada sobre la app existente y abierta en el iPhone 16 del usuario, sin
  desinstalar. Revisión visual/navegación del usuario pendiente. Android no pudo
  iniciar el emulador por falta de disco; instalación en teléfono Android pendiente.
  Analíticos sin cambios.
- Logo oficial compartido por los encabezados y fichas, usando los recursos de
  imagen existentes. No reconstruirlo con tipografías ni tintarlo por completo.
- Contenido con textos neutros, jerarquía consistente y adaptación claro/oscuro.
  En Descubre se permiten acentos puntuales: anillos de historias, bordes y
  “Ver todas”. No agregar pictogramas decorativos o portadas ficticias.
- Carga de Descubre mediante skeletons estáticos, sin spinners para los datos,
  imágenes o paginación. Los errores conservan reintento por fuente. Una respuesta
  fallida no equivale a una lista vacía exitosa. Título/carrusel separados por 12.

## Descubre: contenido y configuración

- Retirados “Capital Norte y Valle Imperial”, “Hoy, cerca de casa.”, fecha y
  encabezado “Patrocinados”. Conservar el logo y el contenido del carrusel.
- Nueve IDs estables, orden inicial: `stories`, `featured_venues`, `entrepreneurs`,
  `offers`, `sponsored`, `community`, `posts`, `weekend_plans`, `passport`.
  El orden real y `hidden_sections` proceden de `/descubre`, por marca.
- API/admin leen el orden legado completo de ocho sin reordenarlo y agregan
  emprendedores al final; guardados nuevos completos de nueve. KMP ignora IDs
  desconocidos, deduplica y completa conocidos faltantes. API antigua sin campos
  nuevos sigue siendo compatible; emprendedores ausentes no se muestran.
- El detalle de un emprendedor usa `detail_image_url` si existe: completa, con su
  proporción real y alto máximo del 70 %, sobre la misma imagen desenfocada, como
  la web. Sin ella, o si falla la carga, usa la imagen de la tarjeta (`image_url`).
- Ocultar conserva posición y contenido. Mostrar respeta además vigencia y
  disponibilidad. Restablecer en admin prepara orden/visibilidad y requiere guardar.
  Recarga aplica cambios; error y paginación conservan la última configuración.
- Destacados, patrocinados y emprendedores sin contenido activo/vigente se omiten
  completamente: sin encabezado, placeholder ni hueco. Los demás estados vacíos
  siguen sus reglas particulares. Retirar contenido al vencer sin esperar recarga.
- `/descubre` devuelve listas con `visible`, `items`, `total`, `next_cursor` y
  catálogo de plazas. Cursores independientes `featured_cursor`,
  `sponsored_cursor`, `entrepreneurs_cursor`; paginar una lista no reemplaza las
  otras ni mueve el layout. Caché de API de hasta 60 s; admin no invalida de forma
  instantánea las cachés de otros despliegues.
- Historias y avisos proceden del feed; al volver a Descubre refrescar historias
  para incorporar novedades de Mi negocio, conservando las anteriores si falla.
  No recargar ofertas/blog como efecto de ese ajuste específico de historias.
- Carrusel de historias: aro dibujado dentro de sus límites, margen vertical de
  4 pt/dp y nombres con dos líneas reservadas para evitar recortes. Compilaciones
  iOS/Android aprobadas y corrección instalada sobre VVN existente en iPhone 16;
  revisión SwiftUI aislada en oscuro con placeholders aprobada. Validación del
  usuario con fotos reales y visual Android pendientes.
- El visor de historias usa toque lateral para navegar, pellizco o doble toque
  para ampliar y arrastre hacia abajo para cerrar. El aro gris identifica una
  historia vista y se conserva localmente por publicación.
- Avisos y blogs abren lectura completa nativa. Cerrar preserva el carrusel.
  Planes conserva su estado provisional a la espera de una agenda estructurada.

## Pasaporte VVN: implementación local del piloto

- 8 de diciembre, PR #5 (`fix/passport-list-design`, pendiente de compilar,
  revisar y mergear): la lista Pasaportes de negocios usa la portada compacta de
  Descubre por reto en iOS y Android; sellos «Compra N» según `target`/`progress`
  vía `PassportChallenge.coverStamps` (shared). Regla vigente: todo cambio de iOS
  se replica en Android en el mismo trabajo.

- Diseño de libreta integrado en SwiftUI y Compose el 6 de diciembre: tarjeta de
  Descubre y detalle, encabezado PASAPORTE, instrucciones y compra elegible claras,
  sellos pequeños con nombres dentro: fila horizontal desplazable solo para
  sellos en la mitad derecha de Descubre (68 pt/dp), detalle en tres columnas con filas adicionales
  sin scroll horizontal (una columna con texto de accesibilidad), sin
  Pendiente ni números decorativos. Sin rayas/costura lateral tras revisar captura
  del usuario: capas de papel, grano sutil y cubierta verde, tarjeta con nombre,
  premio y progreso a la izquierda, sellos a la derecha y
  progreso en cápsula verde oficial #1A7A1A con texto blanco. Ver pasaporte abajo a la derecha. Con texto de accesibilidad
  se apilan resumen y sellos para conservar lectura. Carga centrada en detalle,
  títulos reforzados y premio sin icono.
  Claro cálido y oscuro grafito con texto neutro. Acceso Pasaportes de negocios
  debajo como tira compacta con el mismo papel beige y textura de la libreta, sin cubierta verde ni línea fina interior,
  solo título y chevrón (descartada la fila verde con icono y subtítulo); toda la fila abre la misma lista. El usuario confirmó que la composición
  del pasaporte general en Descubre ya se ve bien.
  Compilaciones iOS dispositivo y Android aprobadas. Actualización instalada en
  iPhone 16 sobre la app existente, con firma verificada. Componentes SwiftUI
  revisados en previsualización aislada con muestras (tarjeta clara lateral según referencia, detalle oscuro en filas de tres y carga centrada),
  sin validar API/QR; revisión del usuario en iPhone y visual Android pendientes.

- Corrección vigente por inspección remota del error SQL 42723: la base compartida
  ClickLocal sí contiene seis tablas privadas y las RPC `vvn_passport_admin` y
  `vvn_passport_api`; su ausencia del checkout local no prueba ausencia remota.
  Se retiró la migración incompatible `20261203040552_vvn_passport_admin.sql`.
  El admin usa ahora `p_op: list|save`, `participants` y versiones MD5 del contrato
  existente. Guardar publica según fechas; sin borrador ni pausa. Una ruta iniciada
  solo permite nombre y ampliación de vigencia. Esta corrección supera las notas
  administrativas posteriores de esta sección. 40 pruebas y compilación local
  aprobadas; sin DDL/DML remoto ni despliegue. Staging no tenía la función admin:
  recuperar fuentes/migraciones reales y comprobar el servicio HTTP por separado.
- Descubre y las fichas consultan los retos activos en la API. Mi negocio
  permite escanear, confirmar compras/canjes, ver el historial y publicar un
  reto si el dispositivo está vinculado a un negocio Pro vigente.
- Consultas del catálogo (31 de diciembre de 2026, pendiente de publicar): al abrir un
  pasaporte se pide solo ese (`challenge_id`) y la ficha de un negocio pide el suyo y el
  general en que participa (`venue_id`), con `passportCatalog`. Descubre y Pasaportes de
  negocios piden todos porque los muestran. La pantalla elige siempre por id, así que
  funciona también si la base ignora el filtro. Requiere la API de VVN-Api #29, ya en
  producción; una API anterior responde 400.
- El catálogo aparece al habilitar Pasaporte en VVN-API y cargar el piloto.
  La migración y el endpoint se prepararon por separado de las apps.
  Consultar [diseño y alcance](PASAPORTE_VVN.md).
- Acceso de propietario corregido el 2 de diciembre: Mi negocio vinculado
  muestra Pasaporte sin depender de la disponibilidad del catálogo público.
  Crear sigue sujeto a `can_configure` de API. iOS/Android compilaron e iOS se
  actualizó en el iPhone. Endpoint de producción `/pasaporte` respondió 404;
  publicación/activación del servicio y prueba real de creación pendientes.
- El check-in se retoma después de terminar y validar el Pasaporte.
- Revisión e implementación posterior del admin: se añadió `/admin/pasaporte`
  a ClickLocalWebApp con creación/edición de borradores, publicación explícita,
  pausa y reanudación. Una ruta general activa/programada por marca; reglas
  fijas tras publicar. Migración nueva `20261203040552_vvn_passport_admin.sql`,
  aún sin aplicar remotamente. Las ramas revisadas de VVN-API no incluyen el
  endpoint ni la migración base previamente documentados. La configuración
  del admin no acredita operación móvil ni emisión de accesos de caja. Ver
  `../ClickLocalWebApp/docs/pasaporte-admin.md` desde la raíz de apps.

## Cards y detalles

### Negocios / destacados

- Imagen 4:3, esquinas 18, nombre solo accesible en estas cards. Estado arriba
  a la derecha. Oferta abajo a la izquierda, sobre la píldora de plaza, gap 6.
- Plaza y calificación comparten fila. Nombre de plaza en una línea y el máximo
  ancho disponible, con puntos suspensivos cuando no cabe. No mostrar referencia
  de planta/local debajo de esa píldora; vive en la ficha.
- Destacado abre la ficha nativa del venue, con atribución propia sin duplicar
  la vista normal. Solo seleccionar venues válidos de la marca/zona pertinente.

### Patrocinados

- Card compacta de ancho 241.2 y portada 5:3, padding 10, gap 6. Etiqueta
  “Patrocinado” y título de una línea; sin “Ver más” ni CTA en la card.
- Tocar abre sheet con imagen completa, título y `body` del admin en texto
  plano con párrafos. CTA/destino original dentro del sheet; no navegar al destino
  antes de abrir el detalle. Cerrar conserva scroll; deshabilitar destino al vencer.
- `sponsored_detail_open` es distinto de impresión y clic al destino. Lleva
  `meta.campaign_id` y plataforma; se genera una vez por apertura voluntaria,
  incluidas reaperturas, nunca por recomposición. Su reporte aún está pendiente.
  La pausa global impide enviarlo o acumularlo. No reconstruir aperturas históricas
  desde `sponsored_click`. API anterior sin `body` muestra solo imagen/título.

### Zona emprendedores

- Exclusiva de Descubre. Registros `vvn_entrepreneurs` propios, nunca alta en
  venues ni aparición en Explorar. Admin independiente `/admin/emprendedores`,
  integrado en Orden de Descubre. Sin métricas de venue ni eventos nuevos.
- Card según referencia del usuario: foto 4:3 redondeada, nombre semibold y
  descripción secundaria debajo, ambos en una línea con truncamiento. Ancho de
  imagen igual al de una columna del directorio: `(ancho disponible - 44) / 2`;
  separación 12, margen horizontal 16. El texto añade altura a la card.
- No inventar plaza, estado, oferta, calificación ni subtítulos comerciales.
  Nombre y descripción proceden del admin. Tocar abre sheet con imagen completa,
  nombre, párrafos y contactos opcionales; cierre conserva scroll.
- WhatsApp normalizado con código de país (11–15 dígitos); enlaces HTTPS sin
  credenciales. Deshabilitar contactos si vence mientras está abierto el detalle.
  Reglas de activación, orden, imagen y vigencia en PRODUCT_RULES.md.

### Promociones

- Datos de `/cupones`. Fondo original del tema, borde verde tenue, sin flecha,
  divisor ni “Ver promoción”. Toda la card abre la ficha del negocio.
- Jerarquía final: título original de 22 pt/sp; precio/descuento debajo de 20;
  descripción real de 17 pt iOS / 16 sp Android; negocio ampliado y semibold;
  vigencia secundaria pequeña. No sustituir el título por la descripción.
- No tratar “Promo/Oferta/Cupón” como precio ni inventar descuentos. Si falta
  descripción, no duplicar el título. Es válido no tener precio/descripción.
- Ancho 284, padding 14, gap 8. Título, precio, negocio y vigencia en una línea;
  descripción hasta tres con puntos suspensivos. Respetar escala de texto.
- iOS reserva altura consistente por bloque e impide compresión vertical:
  una card corta no debe cortar la siguiente al deslizar el LazyHStack. Los
  espacios reservados para datos ausentes se excluyen de accesibilidad.
- Descartados: fondo crema, títulos/precios gigantes y versión excesivamente
  alta. Las capturas antiguas no son referencia visual vigente.

## Ficha pública y pedidos

- En Ubicación de iOS, «Cómo llegar» abre Apple Maps y «Abrir en Google Maps»
  es un botón secundario visible de ancho completo. Android delega «Cómo
  llegar» a las apps de mapas del sistema.
- Compartir desde un ticket de promoción exporta un PNG de 1080 × 1080 y lo
  adjunta en el menú nativo, siguiendo la web. Si falla la exportación, comparte
  título, código disponible y negocio en texto. Aplica también en Cupones.
- Ficha continua con portada original, unión curva al cuerpo y separadores
  discretos; no envolver cada sección en cápsulas independientes.
- Palabras clave completas, en filas adaptables sin scroll horizontal ni límite
  artificial de seis. Galería de tres columnas con visor a pantalla completa,
  deslizamiento horizontal continuo, zoom hasta 3× y cierre hacia abajo a
  escala normal. Sin controles visibles de navegación y cierre. Conservar
  acciones accesibles y Atrás en Android.
- WhatsApp usa CTA de ancho disponible, márgenes 16, altura base 48 adaptable,
  icono 20 y texto 16 semibold. Conservar atribución y destinos seguros.
- Horario efectivo considera zona horaria y overrides; núcleo compartido es la
  autoridad de apertura y vigencia. Mantener las reglas completas de intervalos,
  valoración y frescura de PRODUCT_RULES.md y las pruebas del núcleo.
- Pedidos a domicilio usan enlaces configurados y validación de destinos.
  Conservar la detección/selección de alternativas y fallback por plataforma;
  no inventar enlaces de delivery ni activar acciones por tener solo un nombre.
- Enlaces universales, 6 de diciembre: publicación y actualizaciones autorizadas.
  PR web #126 fusionado; AASA www público y CDN Apple HTTP 200. Nueva build iOS
  firmada correctamente e instalada sobre VVN existente en el iPhone DC16;
  el usuario confirmó apertura del enlace compartido.
  Android APK directa compilada y firma verificada; assetlinks publicado con PR
  #127 y HTTP 200 JSON público, sin redirect y certificado correcto. Prueba
  física Android pendiente por falta de dispositivo conectado. Android
  asocia solo www por compatibilidad con <=11; parser acepta www/apex y comparte
  www. Apex antiguo sigue pendiente de excepción al redirect. No cambia API,
  DNS, datos ni analíticos. [Guía y evidencia](deep-links/README.md).

## Mi negocio: acceso y edición privados

- Más → Mi negocio. Solo propietarios Pro vigentes; vigencia nula sin fin
  programado. Comparar fecha de vigencia con el día de America/Mexico_City según
  contrato, independiente de visibilidad pública del venue.
- Un negocio por instalación y hasta tres teléfonos por negocio, cada uno con su
  QR y revocación individual desde el admin. Sin cuenta, contraseña
  ni SMS. QR privado generado por admin, un uso, 24 h; nuevo QR cancela el anterior.
  Mostrar nombre/portada antes de confirmar; previsualizar no consume el QR.
- Credenciales seguras: Keychain ThisDeviceOnly en iOS y archivo cifrado con
  Android Keystore fuera de backups. No copiar, registrar ni incrustar tokens.
  Renovar Pro no revive acceso revocado; cambio de teléfono requiere nuevo QR y
  revocar el anterior. No borrar vinculación al instalar una actualización.
- Guardar publica cambios explícitos; edición conserva borrador y avisa antes de
  descartar. Respetar revisión/conflictos, recarga, errores y límites de archivos.
  No cambiar endpoints, validadores ni permisos por un ajuste visual.
- El propietario edita nombre, categoría, descripción, etiquetas, WhatsApp,
  Instagram, sitio web, botón de contacto y enlaces de Rappi, DiDi Food y Uber
  Eats. También edita horarios semanales e intervalos, logo/portada,
  menú/productos, servicios, catálogo PDF, galería, promociones/cupones y
  novedad del día. Menú y servicios dependen del tipo, la galería admite hasta
  10 fotos y la novedad dura 24 h. El campo de foto aclara que aparece en la
  historia de Descubre.
- Ubicación, tipo de negocio, estado manual, plan, pagos, plaza/zona, destacados,
  patrocinados y gestión de QR y revocación corresponden al admin. El servidor
  deriva la fecha del catálogo PDF. [API #11](https://github.com/dcoria7/VVN-Api/pull/11)
  está fusionado. Falta verificar estas restricciones con la build final.
- Tras revocar el acceso, la app descarta la vinculación local al comprobarla y
  orienta a solicitar y escanear otro QR. **Reintentar acceso** aparece cuando
  la app conserva una credencial y puede consultar el servidor. El formulario
  y este mensaje requieren una build nueva. Android compiló y pasaron las
  pruebas del formulario y la verificación de tipos de iOS. Falta comprobar
  estos cambios en los dispositivos.
- Diseño actual: cabecera de ficha y tarjetas con título/explicación. Textos,
  enlaces, edición y confirmaciones neutros, **sin verde**; botones primarios
  neutros de alto contraste. Errores/destructivas conservan rojo. Aplicar al área
  del propietario, formularios y sheets; no cambiar globalmente el tema público.

### QR de App Review en producción

- El generador vive en `/review/owner`. Cada QR crea una ficha demo aislada y
  dura 24 h, con un solo canje. Se comprobó en producción desde el iPhone:
  emisión, vinculación y guardado de un cambio en la descripción.
- Si no hay otra demo visible, emitir un QR activa la nueva en el carrusel
  **Negocios destacados**. Se puede apagar desde el admin y la tarjeta vence.
  La demo queda inactiva y sin fraccionamiento en la base. Se comprobó que el
  DTO de Destacados la entrega activa en producción tras
  [API #10](https://github.com/dcoria7/VVN-Api/pull/10).
- Para repetir la prueba, revocar desde la ficha demo del admin, volver a
  entrar a Mi negocio y generar otro QR desde el enlace privado.

## Estado comprobado y pendientes

- Actualización del 2 de diciembre: código local actual compilado con
  `VVN-Production` / `ProductionDebug`, instalado y abierto en el iPhone del
  usuario sobre `com.dc.vvn`, sin desinstalar ni borrar datos. Ambiente y URL
  de producción comprobados en el bundle. Analíticos pausados. Esta instalación
  no valida los gestos, flujos privados ni Android; revisión manual pendiente.
  El primer build falló por KLIB duplicadas de rutas Kotlin/Native anteriores;
  regenerar `:shared:clean :shared:assembleVvnKitReleaseXCFramework` resolvió el
  fallo y la siguiente compilación firmada fue aprobada.
- Consulta de cierre del 1 de diciembre: `/descubre` respondió 200/`ok:true`, nueve
  secciones, `hidden_sections` y contenido en destacados, patrocinados y
  emprendedores. El 500 del 30 de noviembre por columna faltante es histórico;
  este cierre no aplicó SQL ni desplegó su corrección.
- Antes de nuevas migraciones, conciliar historial/esquema real de producción
  y staging. No aplicar a ciegas la visibilidad antigua de ocho: emprendedores
  redefine su función para nueve. No asumir migración de `body`/eventos validada
  solo porque el endpoint general devuelve 200.
- Migraciones canónicas en admin, copias en API: `20261130050725_sponsored_campaign_body.sql`,
  `20261130054508_discover_section_visibility.sql`, `20261130055601_entrepreneurs_discover.sql`.
  Publicar API compatible antes de admin que guarde nueve; no revertir luego
  a una API estricta de ocho. El cierre de apps no despliega esos repositorios.
- En el cierre del 1 de diciembre, los builds de iOS y Android se instalaron en
  el iPhone y emulador. Pruebas nativas iOS de ese cierre: promociones compactas
  sin recorte, emprendedores con sheet y exclusión de Explorar, Más sin selector
  y entrada a Mi negocio.
  Capturas y resultados locales ignorados por Git. No repetir ni ampliar la
  evidencia más allá del alcance registrado en ITERATION_LOG.md.
- Pendiente manual: dashboard y formularios de Mi negocio con vinculación real,
  revisión del usuario en iPhone y cobertura visual completa Android. No fabricar
  sesiones privadas ni contenido de producción para validar apariencia.
- [PR de apps #2](https://github.com/dcoria7/VVN-App/pull/2) ya fusionado:
  el main remoto comprobado contiene su merge `7267bb9`. La entrega actual es
  PR #3, en borrador. Revisar la matriz de gestos en cada plataforma y validar
  el archive firmado de iOS y el AAB firmado de Android con 16 KB.
- iOS incluye `PrivacyInfo.xcprivacy` con motivo `CA92.1` para `UserDefaults`.
  Queda publicar el aviso actualizado y completar las declaraciones de tienda.
  El generador reutilizable de QR con ficha demo ya cuenta con la evidencia de
  producción descrita arriba; falta repetir el recorrido con la build final.
- Analíticos generales reactivados por solicitud del 7 de diciembre. Push conserva
  su consentimiento y cola separados.
  Distribución App Store/Play Store y reporte por campaña siguen pendientes.

## Reproducir y continuar

- Configuración local y firma no se publican; consultar README para XcodeGen,
  Gradle, fixtures y ambientes. No guardar claves ni tokens en el contexto.
- Ejemplo Android con API publicada: `./gradlew :androidApp:assembleProductionDebug
  -Pvvn.productionApiBaseUrl=https://api.vivevallenorte.com/api/v1` (una línea).
- iOS: `VVN-Production` / `ProductionDebug`, derivación `build-ios-device` ignorada.
  No regenerar identificador/firma por rutina. Compilar dispositivo/simulador
  secuencialmente si ambos regeneran VvnKit y aparecen conflictos SKIE.
