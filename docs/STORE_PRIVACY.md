# Declaraciones de privacidad de VVN para tiendas

Preparado el 7 de diciembre de 2026 a partir del código local. No enviado ni
publicado en App Store Connect o Play Console. Completar allí estos valores
después de comprobar el archive/AAB final y publicar el aviso. El manifiesto de
la app y los manifiestos de SDK no sustituyen los formularios de las tiendas.

## Inventario y criterios

- Ambas apps usan `makeRepository` con analíticos generales activos desde la
  autorización del 7 de diciembre. No declarar que solo se miden vistas de ficha.
- Identificadores seudónimos persistentes no equivalen a datos anónimos. No
  marcar como desvinculados los registros asociados a dispositivo, propietario
  o participante de Pasaporte aunque no haya correo o contraseña de ingreso.
- Más → Privacidad y datos controla únicamente la medición de aperturas push;
  no es un interruptor de todos los analíticos. Aceptar notificaciones en el
  onboarding la activa (8 dic 2026); se puede apagar sin dejar de recibir avisos.
- Contenido del propietario se envía a VVN-API: teléfono, perfil de Instagram,
  textos, imágenes y PDF seleccionados. No se envía la fototeca completa.
- Pasaporte guarda validaciones de compra y canje vinculadas a una referencia
  del participante, aunque no procese tarjetas o cobros.
- Con avisos activos, la referencia de Pasaporte se relaciona con la suscripción
  push para enviar avisos a quienes tienen sellos de un negocio o pasaporte
  (26 dic 2026). Desactivar los avisos elimina esa relación.
- Se mide qué campaña patrocinada se mostró o abrió. Declarar datos de anuncios,
  además de interacciones generales. No hay red publicitaria externa ni IDFA.
- Firebase Messaging/Core en iOS y Messaging en Android no implican incluir
  Firebase Analytics o Crashlytics. Los analíticos propios vuelven a activarse;
  Firebase Analytics sigue sin integrarse/activarse por este cambio.

## App Store Connect — App Privacy

URL del aviso: `https://www.vivevallenorte.com/privacidad`.
Respuesta a recogida de datos: **Sí**. Tracking entre empresas: **No**, según
el código revisado. No se solicita ATT para los analíticos propios descritos.

La tabla incluye la app y la información conocida de los SDK integrados.
"Vinculado" describe la asociación técnica; no afirma conocer el nombre del vecino.
La opcionalidad de una función no exime de declararla.

| Categoría de Apple | Evidencia de recogida | Finalidades | Vinculado | Tracking |
|---|---|---|---|---|
| Identifiers → Device ID | Visitante, instalación push y token de entrega | App Functionality; Analytics; Developer’s Advertising or Marketing por envío voluntario de ofertas | Sí | No |
| Identifiers → User ID | Referencias técnicas de propietario y participante de Pasaporte | App Functionality; Developer’s Advertising or Marketing por avisos según sellos | Sí | No |
| Contact Info → Phone Number | WhatsApp que el propietario publica en Contacto | App Functionality | Sí | No |
| User Content → Photos or Videos | Logo, portada, galería, imágenes de promociones y novedades | App Functionality | Sí | No |
| User Content → Other User Content | Información del negocio, textos, PDF, calificaciones y retos | App Functionality | Sí | No |
| Purchases → Purchase History | Validaciones de compra/canje y progreso de Pasaporte | App Functionality; Developer’s Advertising or Marketing por avisos según sellos | Sí | No |
| Search History | `search` y `search_no_results`, con término `q` | Analytics | Sí | No |
| Usage Data → Product Interaction | Apertura de app, tabs, ficha, contactos, delivery, promociones y aperturas push autorizadas | Analytics | Sí | No |
| Usage Data → Advertising Data | Impresiones, aperturas y clics de campañas patrocinadas | Analytics | Sí | No |
| Diagnostics → Other Diagnostic Data | Manifiestos de Firebase Messaging, Installations y GoogleDataTransport consultados en dependencias locales | App Functionality y Analytics, según el SDK | No según esos manifiestos | No |
| Other Data → Other Data Types | Metadatos de Firebase, declarados por el manifiesto de Messaging | Analytics según el SDK | No según ese manifiesto | No |

El manifiesto principal incluye los nueve primeros tipos. Los manifiestos de
SDK conservan sus propias declaraciones: no editarlos ni copiar todos sus tipos
al manifiesto principal. Generar el informe agregado del archive final para
confirmar estas dos filas adicionales y las dependencias realmente enlazadas.
Una carpeta descargada de Firestore o Crashlytics no prueba que estén en la app.

No hay campos nativos de correo, nombre personal, domicilio, datos bancarios,
contactos del teléfono, audio, salud o ubicación del visitante en los flujos
revisados. El nombre comercial puede ser información personal en ciertos casos;
el contenido se declara como aportación del propietario. No confundir los pines
públicos de establecimientos con recoger la posición actual del vecino.
Si cambia un formulario o un SDK, volver a evaluar las categorías.

## Google Play — Data safety

Respuesta inicial a recogida de datos: **Sí**. Datos cifrados en tránsito:
**Sí para los flujos propios de producción revisados (HTTPS)**. Revisar también
los SDK y destinos de la versión final; no trasladar excepciones HTTP de staging.

| Categoría de Google Play | Recogido | Necesario u opcional | Finalidades propuestas |
|---|---|---|---|
| Device or other IDs | Sí | Necesario para las métricas generales/votos; push es opcional | Analytics; App functionality; Fraud prevention, security and compliance; Advertising or marketing por ofertas push |
| Personal info → User IDs | Sí | Necesario al usar Mi negocio/Pasaporte; sin registro obligatorio para explorar | App functionality; Account management; Advertising or marketing por avisos según sellos |
| Personal info → Phone number | Sí | Opcional al editar Contacto | App functionality |
| Photos and videos → Photos | Sí | Opcional al publicar imágenes | App functionality |
| Files and docs | Sí | Opcional al subir catálogo PDF | App functionality |
| App activity → Other user-generated content | Sí | Opcional al publicar o calificar | App functionality |
| Financial info → Purchase history | Sí | Opcional al usar Pasaporte | App functionality; Fraud prevention, security and compliance; Advertising or marketing por avisos según sellos |
| App activity → In-app search history | Sí | Se recoge al buscar; sin control separado de analítica general | Analytics |
| App activity → App interactions | Sí | General activa; aperturas push se activan al aceptar avisos en el onboarding y se pueden desactivar | Analytics |

Las impresiones/clics de anuncios forman parte de App interactions en Google;
no inventar una categoría separada de Advertising Data en ese formulario.

**Compartido con terceros:** no equiparar proveedor de servicio con venta de
datos. Revisar las excepciones de Google para encargados y transferencias
iniciadas por el usuario (publicación voluntaria de contenido). Los campos de
teléfono, fotos y textos son públicos al guardar. Las validaciones de Pasaporte
se presentan al comercio autorizado. No marcar toda la información como privada
ni contestar "no compartido" de forma automática para todos los flujos.

**SDK Android:** comprobar Messaging, Installations, Google Play services/code
scanner y MapLibre/red de mapas. Messaging usa metadatos técnicos e IDs de
instalación. Google code scanner procesa imágenes en el dispositivo sin
almacenarlas en Google; ML Kit puede enviar métricas de uso y rendimiento.
Completar Device or other IDs y, cuando corresponda a las versiones/invocaciones
incluidas, Diagnostics u Other app performance data según la guía del proveedor.
No declarar Crash logs por tener Firebase si Crashlytics no está integrado.

**Eliminación:** se ha preparado un aviso que permite solicitarla por el contacto
existente. No afirmar una función de eliminación dentro de la app, borrado
instantáneo o una URL de autoservicio que no existen. Si Play exige una URL de
solicitudes, usar la página pública solo después de publicar el procedimiento
y comprobar que identifica claramente VVN y el canal de solicitud. Evaluar la
pregunta de creación de cuentas con el flujo real de credenciales/QR; la ausencia
de contraseña no prueba que toda política de eliminación de cuentas sea ajena.

## Lo que queda para dar el punto por cerrado

1. Aplicar y publicar `docs/patches/vvn-privacy-terms-2026-12-07.patch` desde una
   sesión con escritura en el proyecto web; verificar las URLs públicas.
2. Archive iOS: confirmar manifiesto principal actualizado y recursos de SDK,
   generar Privacy Report, revisar el agregado y validar con Xcode.
3. AAB Android: confirmar dependencias finales y sus declaraciones de datos.
4. Trasladar las respuestas a App Store Connect y Play Console; revisar en
   especial la clasificación de SDK y las excepciones de compartición de Google.
   No se han consultado ni modificado las cuentas de las tiendas en esta tarea.

Desactivar notificaciones/medición elimina pendientes del dispositivo y solicita
la baja de suscripción al sincronizar; no borra por sí solo el historial remoto.
No se dispone de un plazo automático de retención general del servidor que se
pueda prometer. Pendientes push: máximo 64/30 días, únicamente en el dispositivo.

## Fuentes oficiales consultadas

- [Apple: App Privacy](https://developer.apple.com/app-store/app-privacy-details/)
- [Apple: privacy manifests](https://developer.apple.com/documentation/bundleresources/privacy-manifest-files)
- [Firebase: declaraciones Apple](https://firebase.google.com/docs/ios/app-store-data-collection)
- [Firebase: declaraciones Google Play](https://firebase.google.com/docs/android/play-data-disclosure)
- [Google Play: Data safety](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en)
- [Google code scanner](https://developers.google.com/ml-kit/code-scanner)
- [ML Kit: privacidad](https://developers.google.com/ml-kit/terms)
