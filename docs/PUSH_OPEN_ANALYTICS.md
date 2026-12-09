# Aperturas de notificaciones VVN

Decisión del 6 de diciembre de 2026: habilitar aperturas de push con
consentimiento separado. Más tarde el usuario autorizó también las vistas de
ficha de negocio, iguales desde tap o enlace y sin evento por apertura de link.
El 7 de diciembre el usuario reactivó los analíticos generales de ambas apps
(`analyticsEnabled = true`, `venueViewsEnabled = true`). Esta autorización no
modifica el consentimiento separado de aperturas de push.

## Qué mide

Una primera apertura por campaña e instalación al **tocar** la notificación.
Recibirla, mostrarla, descartarla, abrir VVN desde su icono o recomponer una
pantalla no cuenta. Una instalación no equivale a una persona: un vecino con dos
instalaciones puede aparecer dos veces. No presentar estas cifras como personas
identificadas ni como todas las personas que vieron el aviso.

El admin muestra campaña, instalaciones que abrieron, desglose iOS/Android y un
detalle paginado de 50 con referencia seudónima, plataforma, fecha de primera
apertura y versión de VVN. No recoge nombre del teléfono, modelo, versión del
sistema, serial, IDFA, contactos, ubicación o identidad del propietario de negocio.
No intenta identificar al vecino. El alias estable permite reconocer la misma
instalación entre campañas; por eso es seudónimo, no totalmente anónimo.

## Consentimiento y funcionamiento móvil

En Más → Privacidad y datos, **Medir aperturas de notificaciones** es una opción
que se puede apagar sin dejar de recibir avisos. Desde el 8 de diciembre de 2026
(decisión de Daniel), aceptar notificaciones en el paso tres del onboarding también
la activa; el texto de ese paso lo explica. La petición de respaldo en el inicio
(tras "Omitir") también la activa. Decisión confirmada el 6 de diciembre:
retirar el ajuste de Notificaciones y mantenerlo en esta pantalla de privacidad,
junto al aviso público, conservando la preferencia existente. Recibir notificaciones no obliga a
compartir aperturas. La app exige además suscripción y permiso del sistema.
Desactivar medición o notificaciones elimina las aperturas pendientes del equipo;
no borra registros históricos ya sincronizados. Una solicitud ya en curso puede
completarse durante la desactivación.

Solo se conservan pendientes de este analítico, hasta 64 y por 30 días, para
reintentar al volver a primer plano o tocar otro aviso. iOS usa Keychain
ThisDeviceOnly y Android usa AES-GCM/Keystore en noBackupFilesDir. Sin cola de
otros eventos, polling, identificador de visitante ni SDK nuevo de analítica.
Los fallos de red no impiden abrir VVN. Las aperturas rechazadas de forma
permanente se descartan; 429/5xx esperan otra sincronización.

La hora de apertura procede del dispositivo, limitada por servidor a 30 días
hacia atrás y cinco minutos de tolerancia futura. La API guarda también la hora
de recepción. El servidor cuenta atómicamente una vez por comprobante; un reintento
no modifica la primera apertura ni incrementa el conteo.

### Activación de notificaciones y elección de medición

Decisión confirmada del 6 de diciembre: al activar notificaciones se ofrecen
**Activar notificaciones y medir aperturas**, **Solo recibir notificaciones** y
**Cancelar**, con explicación de los datos compartidos. La primera opción activa
la medición únicamente si el sistema permite notificaciones; la segunda la deja
apagada. Cancelar no solicita permiso ni cambia preferencias. No inferir el
consentimiento de medición desde el permiso del sistema fuera del onboarding y su
respaldo del inicio, ni activar medición en instalaciones ya suscritas al actualizar.

El ajuste permanece en Más → Privacidad y datos para cambiarlo después. Si el
sistema rechaza el permiso, no se activa la medición. En iOS, cuando ya estaba
denegado, la elección se conserva solo durante la ida a Ajustes y se aplica si
el permiso se concede al volver, sin guardarla como consentimiento previo. En
Android, tras rechazo del permiso se puede volver a elegir al activar después
de habilitarlo en Ajustes; no se conserva una activación pendiente de medición.
Los analíticos generales se reactivaron el 7 de diciembre. Su autorización
no modifica este consentimiento separado de push.

Validación del flujo nuevo: compilación Android ProductionDebug y compilación
firmada iOS ProductionDebug para dispositivo aprobadas. Comprobados bundle de
producción y firma. Actualización instalada sobre VVN existente en el iPhone 16,
sin desinstalar. Revisión visual y pruebas interactivas de las dos elecciones,
cancelación, permiso denegado y vuelta desde Ajustes pendientes en cada plataforma;
no hubo envío de campañas ni activación de consentimientos por el agente.

## Contrato y seguridad

- La API añade a cada push nueva `vvn_campaign_id`, `vvn_open_receipt` (secreto
  aleatorio por destinatario) y `vvn_environment`. Guarda solo el SHA-256 del
  comprobante; no debe aparecer en logs, errores ni en el admin.
- `POST /api/v1/push/open` recibe `campaignId`, `receipt`, `platform`, `appVersion`
  y `openedAtMs`, más `X-Vvn-Push-Environment`. Exige comprobante emitido para esa
  campaña/plataforma/marca y aplica un limitador separado. Privado/no-store;
  no utiliza X-Visitor-Id, owner credentials ni service role.
- `GET /api/v1/admin/push` incorpora `opens_enabled`, `opened`, `opened_ios`,
  `opened_android`. `?campaignId=UUID&offset=0` devuelve el detalle paginado;
  el servidor del admin sigue verificando sesión, secreto y ambiente.
- La migración **adicional** canónica está en API:
  `supabase/migrations/20261206065356_push_open_analytics.sql`. Requiere la migración
  base `20261204190000_vvn_push.sql` ya existente; no volver a aplicar esa base.
  Añade `opens_enabled`, `vvn_push_deliveries`, RLS, índices y la función agregada
  SECURITY INVOKER `vvn_push_open_summary` para no truncar conteos por el límite
  de filas de PostgREST. No contiene datos ni credenciales.
- Campañas anteriores conservan `opens_enabled=false`: no se reconstruyen
  aperturas históricas. Las apps anteriores reciben nuevas push normalmente,
  pero no reportan aperturas. Requiere actualizar iOS y Android.

## Privacidad y publicación

El aviso público y la explicación móvil deben publicarse junto con la función.
El manifiesto iOS declara Device ID e interacción con el producto para analítica,
sin tracking, vinculados al identificador de instalación/dispositivo. Revisar las
respuestas de App Privacy en App Store Connect y Data Safety en Google Play con
el build final y los SDK realmente incluidos. Una referencia seudónima no justifica
declarar que no se recogen datos ni que todos son desvinculados.

La medición es propia de VVN, sin cruzar datos de empresas ajenas o compartirlos
con intermediarios. No usa IDFA ni añade ATT para este flujo. Esta descripción
no garantiza el resultado de App Review.

Fuentes: [App Privacy](https://developer.apple.com/app-store/app-privacy-details/),
[ATT y datos](https://developer.apple.com/app-store/user-privacy-and-data-use/),
[manifiestos](https://developer.apple.com/documentation/bundleresources/describing-data-use-in-privacy-manifests).

Orden: validar migración con operador real en staging, aplicar una vez por base,
publicar API y admin/privacidad, actualizar las declaraciones de tienda y distribuir
builds nuevas. Activar la medición en instalaciones controladas, enviar una campaña
nueva y comprobar las aperturas de cada plataforma por separado. No habilitar
los analíticos generales para hacer esta prueba.

## Estado y evidencia

Implementación local de API, admin, núcleo compartido y receptores nativos.
API: 298 pruebas, build local y smoke 145/43/63/13 aprobados. Web: 16 pruebas,
tipos/lint y build en modo compile aprobados. SQL: 12 comprobaciones en PGlite
local, incluido aislamiento, deduplicación atómica y agregación de 2,001 aperturas,
con helper de marca simulado; no equivale a validación del operador real de staging.
KMP/Android: 193 pruebas, 192 aprobadas y una integración opcional omitida;
compilación ProductionDebug aprobada. iOS: build StagingDebug para simulador
aprobado de forma independiente, sin firma ni instalación; corregido el uso del
buffer interno con @Observable. Los intentos iniciales fallaron por espacio y
se repitieron tras limpiar únicamente artefactos generados en esta sesión. La revisión visual del reporte quedó
pendiente por indisponibilidad del navegador automatizado. No hubo envíos reales,
migraciones remotas ni despliegues de esta ampliación.

El usuario sí confirmó antes el **transporte push anterior** en TestFlight:
recepción con app abierta, en segundo plano y cerrada, y apertura de VVN al tocar
el aviso. Esa evidencia no prueba este analítico nuevo. Falta probarlo con builds
actualizadas en iOS y Android, incluyendo reintentos, consentimiento desactivado,
cola sin conexión, múltiples campañas y conservación del acceso de Mi negocio.
