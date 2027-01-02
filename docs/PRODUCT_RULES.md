# VVN: reglas de producto y memoria de aplicaciones

Última actualización: 30 de diciembre de 2026, hora de Ciudad de México.

Estado vigente resumido: [CURRENT_CONTEXT.md](CURRENT_CONTEXT.md). Los apartados
de validación con fechas anteriores son evidencia histórica; el estado actual
de publicación se registra en el último cierre y no se infiere de esos informes.

## Android — escaneo y controles de formulario (30 de diciembre)

- Más → Mi negocio → Escanear QR de acceso muestra la cámara dentro de la app;
  el código está en una Mac u otra pantalla. Pasaporte reutiliza el mismo lector
  para acceso, compras y canjes. CameraX y ML Kit con lector QR incluido evitan
  descargar el módulo de Google Code Scanner al usarlo. Solicitar CAMERA solo
  al entrar, revalidar el permiso al regresar de Ajustes y liberar cámara y
  analizador al cerrar. Mantener previsualización y confirmación antes de
  vincular el teléfono; ningún cambio de contrato de QR ni permisos de dueño.
- En formularios de Mi negocio, selección única por fila completa con semántica
  de radio; horario semanal y estado abierto por día activables desde toda la
  fila. Elegir horas con TimePicker de 24 h y guardar `HH:mm`, incluidos hasta
  tres intervalos por día. En Pasaporte, elegir vigencia con DatePicker y
  guardar fecha ISO `AAAA-MM-DD` sin cambiar validaciones ni límites de negocio.
- El `applicationId` Android es `com.dc.vvn` en producción y
  `com.dc.vvn.staging` en staging, igual que los bundle IDs de iOS. El namespace
  Kotlin interno puede seguir `com.clicklocal.vvn`. Cambiar el ID instala otra
  app: preferencias, consentimiento y vínculo Mi negocio no migran. Requiere
  configuración Firebase para cada ID y nueva asociación web de App Links.
  El PR web #157 está abierto y el usuario negó autorización para fusionarlo;
  no presentar el nuevo paquete como asociado en producción.
- Estado: código preparado y revisión estática; el JSON de Firebase producción
  del nuevo paquete fue entregado localmente, comprobado e ignorado por Git.
  Faltan build, instalación y prueba de cámara, permisos, QR y enlaces en
  Android físico. No tomar el build anterior del paquete viejo como validación.


## Onboarding nativo — 7 de diciembre de 2026

Implementación local en SwiftUI y Jetpack Compose. Se muestra una sola vez por
preferencia local (`onboarding.completed.v1` en iOS; `onboarding/completed_v1`
en Android). Orden confirmado: 1 negocios, 2 historias/promociones/emprendedores,
3 notificaciones, 4 Pasaporte. Se puede deslizar o usar Siguiente; Omitir termina
la introducción y Empezar abre Descubre. Ahora no en el paso 3 avanza a Pasaporte.

- Fotos locales reales: Imperial Fitness, Dany Pizza en lugar de Anytime Fitness,
  Bubbles Pets en lugar de Ala Negra, y 7-Eleven. Las imágenes son ejemplos del
  directorio, no una consulta del estado actual ni contenido de recuperación API.
- Sin iconos genéricos decorativos. El pasaporte reutiliza `PassportPaper` y su
  paleta/textura existente; los círculos ilustrativos no son progreso real ni
  implican un premio concreto. Los recursos permiten mostrar el onboarding sin red.
  Ajuste posterior: sellos ilustrativos ocupan todo el ancho disponible en tres
  columnas, con texto más grande y separación de 10 pt/dp; en iOS el círculo
  determina su tamaño en vez de depender de la altura del texto.
- Al quedar visible el paso 3 se solicita el permiso nativo. Si se omite antes,
  se solicita al entrar al inicio. Se guarda el intento para evitar duplicados
  al volver a una página, recrear la Activity o reabrir la app. Una negativa no
  provoca otra petición automática en el inicio; los cambios posteriores se
  hacen desde Más/Ajustes. iOS comprueba `.notDetermined` y también evita carreras
  con el sync de primer plano. Android 13+ usa Activity Result; versiones anteriores
  ofrecen consentimiento mediante AlertDialog nativo porque no tienen ese permiso.
- En Android la petición depende de Firebase configurado (`push.available`). El
  APK ProductionDebug del 29 de diciembre se generó sin
  `src/production/google-services.json` y por eso no apareció el permiso. Desde
  el 30 de diciembre, Debug y Release de producción validan la presencia del
  archivo durante la build. El ID vigente de Android es `com.dc.vvn` en
  producción y `com.dc.vvn.staging` en staging; Firebase debe usar esos IDs.
  El JSON correcto se agregó localmente el 30 de diciembre; pendiente recompilar
  y validar permiso y entrega en el teléfono; no versionar el JSON.
- Conceder en el paso tres del onboarding habilita la suscripción y la medición de
  aperturas (decisión de Daniel, 8 dic 2026). El texto del paso lo explica y la
  medición se apaga en Más → Privacidad y datos. La petición de respaldo en el inicio
  (tras "Omitir") también la activa, por decisión de Daniel. En Android < 13 el diálogo
  propio incluye la misma explicación. Se conserva la decisión previa de quien ya tenía
  permiso y desactivó VVN en Más.
- Los enlaces entrantes esperan al fin del onboarding. Android conserva el enlace
  pendiente al recrear la Activity. No hay eventos nuevos, cambios de API ni despliegues.
- Validación del 8 de diciembre: `:androidApp:compileStagingDebugKotlin`
  aprobado; `:shared:allTests` aprobado (Android host y simulador iOS);
  `xcodebuild -scheme VVN-Staging -configuration StagingDebug` para simulador
  genérico terminó en BUILD SUCCEEDED. Production Android no se compiló porque
  exige la URL local del ambiente. Las comprobaciones aisladas previas quedan
  como evidencia histórica de la etapa anterior.
- Pendiente: ejecución y prueba visual/interactiva en ambas plataformas, capturas,
  texto grande/oscuro y prueba real de permitir/denegar en paso 3, omitir desde
  paso 1 e inicio sin petición repetida, más instalación en dispositivo físico.


## Cierre vigente: revisión para Apple del 7 de diciembre

Entrega en [PR #3](https://github.com/dcoria7/VVN-App/pull/3), borrador hacia
main; sin merge ni despliegue. Evidencia y pendientes en ITERATION_LOG.md.
Este cierre reemplaza la pausa de analíticos de notas anteriores: envío general
activo en código para ambas apps, push con consentimiento separado. Las notas
antiguas de pruebas con pausa conservan su alcance histórico, no son una orden
vigente de desactivación. No añadir evento extra por link ni reenviar históricos.

El usuario confirmó que no hay botón visible de reporte en ficha y pidió no
reparar funciones no visibles: no conectar el código de reporte ni añadir un
botón dentro de este alcance. Una eventual exigencia de moderación de la tienda
requiere propuesta separada. Mantener Pro/QR; el riesgo de contratación externa
no se considera resuelto al abrir WhatsApp. El escáner debe recuperar el permiso al volver de Ajustes y detener la cámara
al salir. El texto del permiso incluye Mi negocio y Pasaporte; ajustado el
7 de diciembre, pendiente prueba interactiva del ciclo de permisos y QR.

Privacidad: manifiesto aplicado localmente, matriz preparada en STORE_PRIVACY.md
y textos web en parche. No declarar el punto completo hasta publicación web,
comprobación del archive/SDK/AAB y formularios de consolas. No cambiar permisos,
credenciales, base ni beneficios Pro mediante una actualización documental.

## Protocolo de mantenimiento

Leer junto con AGENTS.md al retomar el proyecto. Al escuchar “travesura
terminada”, incorporar decisiones nuevas, flujos, contratos, comprobaciones y
pendientes de la iteración. Conservar el estado real de cada función y reemplazar
reglas superadas. No confundir implementación local, validación en staging y
publicación en producción.

## Plataformas y fuentes

- En iOS, `PrivacyInfo.xcprivacy` declara `UserDefaults` con motivo `CA92.1`.
  Se usa para recordar el fraccionamiento, conservar localmente el contexto de
  enlaces entrantes a fichas y migrar al llavero el identificador anterior de
  calificaciones, borrando la copia antigua tras la migración.
  Actualización del 7 de diciembre para la revisión de tiendas: declara también
  Device ID, User ID, Phone Number, Photos or Videos, Other User Content,
  Purchase History, Search History, Product Interaction y Advertising Data.
  Vinculados a referencia técnica de dispositivo/propietario/participante y sin
  tracking. Finalidades detalladas y respuestas de tienda en STORE_PRIVACY.md;
  no equiparar consentimiento de push con control de analítica general.
  Los SDK conservan sus manifiestos propios; comprobar el agregado del archive
  final. Cambio de declaraciones, sin añadir permisos o eventos. Validación
  local de plist/diff aprobada; formularios de consolas y publicación web pendientes.

- iOS usa SwiftUI; Android usa Jetpack Compose; reglas y acceso a datos se
  comparten en Kotlin Multiplatform. Consultar siempre las skills de plataforma
  indicadas en AGENTS.md antes de cambiar las apps.
- Todo contenido dinámico de las apps debe consumir VVN-API. Base final de
  producción: `https://api.vivevallenorte.com/api/v1`. No consultar Supabase
  directamente desde las apps ni sustituir contenido real por fixtures.
- `vvn-pruebas` es staging; no confundir sus registros con producción.
- Enlaces compartidos canónicos con www; parser seguro compatible con www/apex.
  El usuario autorizó publicar web y actualizar ambas apps el 6 de diciembre.
  AASA iOS publicado (PR web #126), comprobado HTTP 200 en www y CDN Apple.
  Nueva build iOS firmada e instalada en iPhone DC16 sin desinstalar.
  Android usa APK directa: firma local real verificada, assetlinks fusionado en
  PR #127, publicado y comprobado HTTP 200 JSON sin redirect; APK ProductionDebug
  compilada. Play App Signing pendiente de su
  certificado. Android declara solo www para evitar fallo de todos los hosts
  en Android <=11 cuando apex redirige. Enlaces antiguos apex requieren una
  excepción futura al redirect. Validación física pendiente en
  Android; usuario confirmó enlace compartido en iPhone. [Estado y pruebas](deep-links/README.md).
  Los analíticos generales se reactivaron por solicitud del 7 de diciembre.

## Notificaciones: administración y consentimiento

- El usuario confirmó Firebase, configuración de apps y certificados el 5 de
  diciembre. Esta iteración integra admin/API; no modifica las apps ni certifica
  recepción física o publicación.
- Suscripción voluntaria desde Más → Notificaciones. API guarda identidad de
  instalación como hash, token FCM, plataforma y última sincronización. La baja
  elimina la suscripción y se sincroniza al recuperar conexión.
- Admin → Notificaciones VVN: título de hasta 80 caracteres, mensaje de hasta
  240, iOS/Android/ambos, revisión y confirmación de envío inmediato. Público
  limitado a 500 instalaciones suscritas que sincronizaron en los últimos 30 días.
- Admin autenticado llama a VVN-API con secreto y ambiente verificados. Solo API
  tiene credenciales de Firebase. Nunca exponerlas al navegador ni usar service
  role como alternativa al operador/RLS de la API.
- Campaña reservada con UUID antes de enviar. Reintentar conserva ese ID y no
  repite una campaña; reutilizarlo con otro mensaje produce conflicto. Historial
  de últimos 20 envíos con aceptados, omitidos/rechazados e inciertos. Aceptación
  de Firebase no equivale a entrega o lectura. Un proceso interrumpido puede dejar
  estado pendiente; consultar no lo reanuda ni vuelve a entregar.
- Tocar el aviso abre VVN. No hay programación, adjuntos ni destino específico.
  La excepción autorizada del 6 de diciembre mide únicamente primeras aperturas
  por campaña e instalación, con consentimiento separado. Los analíticos
  generales se reactivaron el 7 de diciembre sin modificar ese consentimiento.
- Integrado localmente en admin/API, con una migración canónica
  `20261204190000_vvn_push.sql` en VVN-API, pendiente de aplicación remota.
  Publicar API antes de admin y validar el primer envío con audiencia controlada.
  Guía en `../ClickLocalWebApp/docs/notificaciones-admin.md`.

### Avisos según sellos del Pasaporte (26 de diciembre)

- El admin puede limitar un envío a clientes con sellos de un negocio, de un pasaporte
  o de ambos. El usuario eligió usar el permiso de avisos existente, sin otro permiso.
- Con avisos activos, ambas apps mandan la credencial del Pasaporte (`X-Vvn-Passport`)
  al sincronizar la suscripción; la API guarda solo su hash. Nunca crear un Pasaporte
  solo para esto, ni bloquear la suscripción si la credencial no se puede leer.
- Desactivar los avisos elimina la relación. Reinstalar crea otro Pasaporte.
- Publicar migración, API, admin y aviso de privacidad antes que las apps, y actualizar
  App Privacy/Data Safety con [STORE_PRIVACY.md](STORE_PRIVACY.md).

### Aperturas: excepción autorizada el 6 de diciembre

- El usuario eligió detalle seudónimo básico: campaña, referencia de instalación,
  iOS/Android, fecha y versión de VVN; sin modelo ni versión del sistema. No se
  identifica a personas ni se vincula con propietarios/visitantes.
- Una primera apertura por campaña e instalación al tocar el aviso. Los
  reintentos no duplican; recepción, presentación y apertura desde el icono no
  cuentan. No reconstruir aperturas anteriores ni equiparar instalaciones a personas.
- Ajuste Medir aperturas de notificaciones en Más → Privacidad y datos, junto al aviso
  público. Notificaciones conserva únicamente la preferencia de recepción de push.
  Al mover el ajuste se conserva su valor existente, sin activar medición automáticamente.
  Validación local del traslado: compilación Kotlin Android ProductionDebug e iOS
  ProductionDebug firmada para dispositivo aprobadas. Revisión visual y prueba
  funcional del consentimiento en ambas plataformas pendientes. Actualización
  instalada sobre VVN existente en el iPhone 16, sin desinstalar.
- Al activar notificaciones se ofrece Activar notificaciones y medir aperturas,
  Solo recibir notificaciones o Cancelar. La primera habilita ambas tras permiso
  del sistema; la segunda deja medición apagada. Cancelar no cambia preferencias.
  La actualización no activa medición para instalaciones ya suscritas.
- Medición opcional, desactivable sin dejar de recibir push. Desde el 8 dic se
  activa al aceptar notificaciones en el onboarding o en su respaldo del inicio; en
  Más el usuario elige;
  al desactivarla se purgan pendientes locales. Solo esta cola cifrada está
  permitida (64 elementos/30 días); no reactivar la cola de analíticos generales.
- Detalle y límites: [PUSH_OPEN_ANALYTICS.md](PUSH_OPEN_ANALYTICS.md). Implementación
  local; requiere migración adicional, API/admin y builds nuevas antes de validar
  aperturas reales en cada plataforma. Actualizar App Privacy/Data Safety y aviso
  público; el dato persistente es seudónimo, no totalmente anónimo.
- Transporte push anterior confirmado por el usuario en TestFlight: recepción
  abierta/segundo plano/cerrada y tocar abre VVN. Android y el analítico nuevo
  requieren su propia prueba; no inferirlos de esos resultados.

## Navegación y diseño vigentes

- Iconos de instalación confirmados el 2 de diciembre: iOS usa `Foto 1.jpg`
  proporcionada por el usuario, convertida a PNG RGB de 1024 × 1024 sin recorte
  en `AppIcon.appiconset`. Android usa los recursos de `VVN-AppIcon-Android.zip`:
  cinco densidades, foreground transparente y fondo `#F8F7F3`; iconos normal
  y redondo comparten esa composición adaptativa. El recurso de Google Play
  de 512 × 512 se conserva en `store-assets/android/VVN-GooglePlay.png`.
  Son recursos del launcher/tienda; los logos dentro de las pantallas conservan
  su configuración propia.
- Tabs, en este orden: Descubre (inicio, icono Home), Explorar, Más.
- Más no incluye selector de fraccionamiento (confirmado el 1 de diciembre).
  La selección del directorio permanece en Explorar. Reorganización local del
  6 de diciembre, con agrupación nativa en ambas plataformas y nombres propios
  inspirados en la referencia del usuario:
  1. Notificaciones: Novedades de la zona y su control de recepción, solo cuando
     está disponible. La medición se configura en Privacidad y datos.
  2. Para tu negocio: Administrar mi negocio (mismo acceso privado) e Impulsa tu
     presencia, que abre WhatsApp directamente al contacto de VVN publicado en
     `/config`, con una consulta sobre presencia del negocio. Confirmado el 7 de
     diciembre: conservar ambos botones y sustituir también el destino de
     «Reclamar este negocio» por WhatsApp, incluyendo el nombre de la ficha en el
     mensaje. Preferir la app instalada y usar `wa.me` como alternativa. Si falla
     la consulta o falta contacto válido, avisar y permitir otro intento; nunca
     volver a `/planes` ni inventar un teléfono. Corrección posterior del 7 de
     diciembre: `/config` de producción devolvió WhatsApp nulo y el usuario
     confirmó `3314050169` como contacto de VVN. SwiftUI/Compose conservan prioridad
     del número válido de API y usan ese contacto autorizado como respaldo,
     normalizado a `523314050169`, para ambos botones. Implementado en ambas
     plataformas; validación de apertura real pendiente. No modifica Pro, QR ni
     reportes. El riesgo de revisión sobre contratación externa sigue pendiente.
  3. Acerca de VVN: nombre, descripción de la zona, versión real del bundle/variante
     y Abrir el directorio web.
  4. Estamos para ayudarte: Cómo funciona VVN (preguntas frecuentes), Escríbenos
     (contacto existente y correo de API) y Conversemos por WhatsApp si está configurado.
  5. Información y confianza: Privacidad y datos (`/privacidad`) y Condiciones de
     uso (`/terminos`). Sustituye el orden anterior de privacidad bajo preguntas.
  Ninguna fila web/ayuda/legal lleva flecha. El acceso interno del propietario
  conserva su indicador de navegación. Filas completas pulsables, texto ampliable
  e iconos neutros; no inventar perfiles sociales ni datos de empresa.
  Validación del ajuste: APK ProductionDebug y build iOS ProductionDebug para
  simulador aprobados, framework KMP regenerado y tipos de la vista SwiftUI
  comprobados con colaboradores de prueba. El 6 de diciembre se compiló y verificó
  la firma de ProductionDebug para dispositivo, con bundle `com.dc.vvn` y API de
  producción; se instaló sobre la app existente y se abrió en el iPhone 16 del
  usuario, sin desinstalar. El marcador de instalación de Pasaporte conservó una
  fecha anterior a la actualización; el acceso de propietario requiere validación
  funcional. Revisión visual del usuario y XCTest pendientes. El emulador Android
  rechazó iniciar por falta de disco; no se borraron artefactos para continuar.
  Los consentimientos y los analíticos no se modificaron.
- Cupones no es un tab: se abre desde “Ver todas” en las ofertas de Descubre.
- Logo oficial: composición “Vive / Valle Norte / by ClickLocal”, a la izquierda
  de la barra superior, sin cápsula ni fondo decorativo. Colores del componente
  web `src/components/vvn/VvnLogo.tsx`: gris `#2D3130` y verde `#1A7A1A`.
  El recurso del encabezado conserva sus colores: iOS renderizado original,
  Android Image sin tinte. Encabezados de Descubre, Explorar y Más y logo
  de la ficha de negocio reutilizan un solo componente `VvnLogo` por plataforma;
  no reconstruir el logo con fuentes del sistema ni colores dinámicos del tema.
  La variante horizontal Android sin uso fue retirada. En oscuro se aclaran
  “Vive” y “by ClickLocal” a
  blanco para legibilidad y se conserva el verde original de “Valle Norte”.
  Corrección local del 27 de noviembre: PNG de Android exportado del mismo PDF
  vectorial de iOS; colores de ambos recursos comprobados. Android producción
  debug compiló. Compilación iOS y revisión visual pendientes: validación
  interrumpida con unos 309 MB libres y arranque de emulador rechazado por
  falta de espacio. La unificación posterior del componente en encabezados y
  fichas volvió a compilar en Android y pasó el análisis de sintaxis Swift;
  validación completa de Xcode y revisión visual todavía pendientes. Dos
  intentos de Xcode (destino concreto y genérico) quedaron sin iniciar tareas;
  se detuvieron los procesos propios tras comprobar sintaxis y build Android.
  Esta corrección aún no se instaló en el iPhone.
- En Explorar: logo, buscador, selector Capital Norte / Valle Imperial.
- El buscador de Explorar sigue el de la web pública. La API entrega
  `search_index.venues` y `search_index.parques` en
  `GET /api/v1/fraccionamientos/{slug}`: ambos son mapas de ID a texto
  normalizado. La app filtra al escribir sin volver a pedir el catálogo. Cada
  palabra de la consulta debe coincidir parcialmente. En negocios se indexan
  giro, alias, etiquetas, plaza, referencia, descripción y dirección. En el
  chip Parques se buscan nombre y amenidades. El estado vacío admite hasta
  tres sugerencias de negocios. Si falta una entrada o el índice completo, se
  construye el texto desde los campos públicos de esa entidad.
- Encabezados de Explorar: “Abiertos ahora” y “Cerrados ahora” sin números
  junto al título, en iOS y Android. Los totales internos siguen sirviendo a
  la paginación. Compilaciones aprobadas y actualización instalada en el iPhone.
- Selector de fraccionamiento: dos segmentos iguales, activo verde y texto
  blanco; inactivo con el fondo normal de la pantalla. Persistir la elección y
  recargar el directorio sin mezclar respuestas anteriores.
- Descubre no tiene buscador. Encabezado plano, sin globos dentro de globos.
- Descubre usa títulos de sección con la misma jerarquía de Explorar
  (`title3.bold` en iOS; `titleMedium` en Android). Títulos y textos del contenido
  neutros: principales oscuros y secundarios grises, con adaptación al tema.
  Acentos verdes puntuales: anillos de historias, bordes discretos y “Ver todas”.
  Sin iconos decorativos genéricos en ubicación, ofertas, avisos o estados vacíos;
  tampoco usar pictogramas como sustitutos de portadas. Referencia visual:
  web pública revisada el 27 de noviembre, con protagonismo de contenido e
  imágenes reales. Conservar controles nativos de navegación y accesibilidad.
  Conservar el logo. Esta regla reemplaza la prohibición anterior de verde en
  todas las acciones de Descubre. Compilación iOS para dispositivo y Android
  staging aprobadas; actualización instalada en el iPhone el 27 de noviembre.
  La revisión anterior con iconos verdes quedó superada por la solicitud de
  retirarlos. Captura histórica de ese diseño:
  `artifacts/descubre-style/green-production.png` (ignorada por Git).
  Retirada de pictogramas compilada en iOS y Android, instalada en el iPhone y
  revisada en simulador con producción. Captura vigente:
  `artifacts/descubre-style/no-decorative-icons.png`. En esta revisión posterior
  ya aparecía nuevamente la historia de Laboratorio Del Valle en el feed real.
- Verde de badges: `#1A7A1A`; oferta: `#FE9A00`, con icono/texto blanco, como web.
- Cards de negocios: proporción 4:3; sin nombre visible, conservando nombre
  accesible. Etiqueta “Oferta” en la esquina inferior izquierda, encima de la
  píldora de la plaza con separación de 6 pt/dp, para liberar la parte superior
  izquierda de la imagen. Sin plaza, mantener la etiqueta anclada abajo. Aplica
  a Explorar y a destacados porque comparten card; estado abierto/cerrado sigue
  arriba a la derecha. Compilaciones Android/iOS aprobadas y ajuste instalado
  en el iPhone; revisión visual del usuario pendiente. No mostrar la referencia de ubicación debajo de la píldora de la
  plaza (por ejemplo, “Planta alta” o “Planta baja”). La información de ubicación
  continúa en la ficha del negocio. Reutilizar esta card para destacados cuando
  se conecte la sección.
- Nombre de plaza en la card: conservar una línea y mostrar la mayor cantidad
  posible en el ancho restante junto a la calificación; si no cabe, usar puntos
  suspensivos, nunca corte silencioso. Confirmado el 30 de noviembre de 2026;
  corrección implementada en Android (`TextOverflow.Ellipsis`).
- Fotos en la ficha de negocio: cuadrícula de tres columnas en iOS y Android,
  con miniaturas cuadradas y separación de 8 pt/dp. Seis fotos ocupan dos filas;
  las adicionales continúan debajo en el mismo scroll de la ficha, en orden de
  API. Con menos fotos se conservan las tres columnas. Implementado localmente;
  compilaciones iOS (simulador) y Android (staging/producción) aprobadas.
  Cuadrícula iOS revisada con contenido real; revisión visual Android pendiente.
- Tocar una foto de esa cuadrícula abre una vista previa a pantalla completa,
  con fondo negro, imagen completa y contador cuando hay varias fotos. Deslizar
  horizontalmente cambia de foto con paginación continua y finita. Pellizcar o
  tocar dos veces amplía hasta 3×. A escala normal, arrastrar hacia abajo cierra
  el visor. Con zoom, arrastrar mueve la foto. Sin botones de navegación, zoom
  ni cierre; conservar acciones de accesibilidad y Atrás en Android. Mostrar
  carga y reintento en caso de error.
- Referencia confirmada por el usuario: detalle móvil de la web. Conservar la
  foto y proporción del header; unirla al cuerpo mediante esquinas superiores
  curvas. El cuerpo usa una sola superficie clara (adaptada al tema), sin
  cápsulas o tarjetas independientes alrededor de cada sección. Separar
  descripción, calificación, horario y ubicación con líneas discretas.
- Palabras clave: mostrar todas en filas que se ajustan al ancho, sin scroll
  horizontal ni límite de seis. Texto ampliado a subheadline (15 pt) en iOS
  y bodyMedium (14 sp) en Android, padding 12 horizontal y 7 vertical.
  Conservar orden, chips y adaptación al tamaño
  del texto; las etiquetas largas pueden ocupar varias líneas dentro del chip.
  Ajuste del 28 de noviembre compilado en ambas plataformas e instalado en
  el iPhone. XCTest y captura de producción confirmaron las ocho palabras de
  Laboratorio Del Valle en tres filas, sin desplazamiento horizontal:
  `artifacts/venue-detail/ios-keywords-wrap.png`.
- Espaciado superior compacto: categoría a 24 pt/dp desde el inicio de la
  curva (sin otros 20 de relleno); identidad con 10 al final, palabras clave
  con 10 arriba/abajo y Calificación con 12 arriba. Texto, estrellas, chips y
  separadores mantienen su tamaño. Compilaciones iOS/Android staging y
  prueba de interfaz iOS con producción aprobadas; instalado en el iPhone.
  Captura: `artifacts/venue-detail/ios-compact-spacing.png`.
- CTA de WhatsApp: ancho disponible con margen lateral de 16; base de 48
  pt/dp, esquinas de 16, icono de 20 y texto de 16 semibold, como web. Evitar
  sumar el padding nativo a una etiqueta con altura mínima propia. Permitir
  crecimiento con texto accesible; conservar enlaces y atribución existentes.
  Compilado en iOS y Android staging; XCTest con producción aprobado. Altura
  visible medida en captura iOS a texto estándar: 50 pt (48 mínimos más la
  métrica de línea nativa; web 48 px). Captura en
  `artifacts/venue-detail/ios-whatsapp-web-size.png`.
- Liga de WhatsApp propia del negocio (22 de diciembre de 2026, solicitud del
  usuario): si el botón principal es «Página web» y la URL es HTTPS de `wa.me`,
  `api.whatsapp.com` o `wa.link`, ambas apps muestran el CTA de WhatsApp, abren
  esa liga sin modificarla y cuentan el toque como `whatsapp`. Es opcional por
  negocio; número y web normal siguen igual. Regla en `ExternalLinks.whatsAppLink`,
  igual que en la web.
- Actualización del día: separar visualmente de la sección previa con 20
  pt/dp y dejar 20 después. No apilarla pegada al ticket de promociones.
  La ficha no usa iconos decorativos en secciones o metadatos: sin megáfono,
  pin junto a la dirección ni reloj junto a la vigencia. Conservar controles
  funcionales de navegación, compartir, copiar, mapas y CTA.
- Validación del 29 de noviembre: ficha real de Laboratorio Del Valle recorrida
  hasta el final y regreso a Explorar, XCTest aprobado sin enviar votos ni
  contactos. Se sustituyó el LazyVStack principal por VStack para mantener
  estables las alturas de las secciones y evitar un bloqueo al entrar a la
  galería/promociones; la galería conserva su cuadrícula lazy. Compilación
  instalada en el iPhone conservando `com.dc.vvn` y su vinculación. Capturas
  en `artifacts/venue-detail/ios-keywords-larger.png` e `ios-full-scroll.png`.
  La actualización del día ya no estaba vigente en esa respuesta real;
  su separación se mantiene implementada y falta revisarla con una vigente.
- Orden superior: categoría, nombre, estado y frescura; descripción; calificación;
  plaza y horario. El indicador de estado es de solo lectura, estilo switch:
  abierto verde `#1A7A1A`, cerrado gris; no ofrecer un cambio de estado al visitante.
- El banner “Ubicado en” abre el detalle de plaza (aprobado el 27 de diciembre de
  2026), con el mismo orden que la web: portada, nombre, zona y número de locales,
  descripción y amenidades, mapa, “¿Qué encuentras aquí?” y WhatsApp para rentar.
  Usa `GET /plazas/{id}` con el orden de la API; cuenta una vista por apertura
  (`stats/vvn`) y el toque de renta (`plaza_rent`).
- Navegación plaza–negocio: si la ficha se abrió desde la plaza, su banner regresa
  a esa plaza en vez de apilar otra. Al volver, ficha y plaza conservan contenido y
  posición mientras se actualizan. En iOS, toda pila que muestre fichas registra
  `venueDestinations()`.
- “Actualizado hace X min/h/d” usa la fecha válida más reciente entre
  `updated_at`, `status_updated_at` y `daily_update.updated_at`, como la web.
  Sin fecha válida se omite; nunca mostrar edades negativas. Recalcular con el
  ticker de la ficha; no interpretarlo como tiempo que lleva abierto/cerrado.
- Cinco estrellas visibles en la sección Calificación. Consultar el voto propio
  al mostrar los controles, sin requerir “Calificar negocio”. Solo tocar una
  estrella envía el voto; conservar umbral de tres votos para mostrar promedio,
  mensajes de carga/error y selección propia. Lectura por API, sin Supabase
  directo. La pausa de analíticos no impide votos explícitos del usuario.
- Implementado en iOS y Android. Compilaciones iOS dispositivo/simulador y
  Android staging/producción aprobadas; 167 pruebas JVM aprobadas y una
  integración opt-in omitida. XCTest con producción y simulador firmado verificó
  apertura, fecha y cinco estrellas habilitadas tras leer el voto propio; no
  envió calificaciones. La primera revisión sin firma mostró error de Keychain;
  se repitió con firma local y pasó sin modificar el almacenamiento de identidad.
- Instalado en el iPhone conservando identificador y vinculación. Captura real
  en `artifacts/venue-detail/ios-production-information.png` (ignorada por Git).
  Revisión visual Android pendiente: el emulador agotó espacio temporal al
  arrancar con 4 GB y se cerró; no se registró como validación aprobada.
  Los analíticos siguen pausados.

## Descubre implementado

- Ajuste visual del 29 de noviembre implementado localmente: conservar solo el
  logo en el encabezado; sin fecha, “Capital Norte y Valle Imperial” ni “Hoy,
  cerca de casa.”. Patrocinados conserva las etiquetas de cada campaña, sin
  título de sección. Ofertas y comunidad agrupan título y carrusel con separación
  interna de 12 pt/dp, como las otras secciones. Cargas de contenido, imágenes,
  paginación y lector usan skeletons estáticos; conservar datos anteriores al
  actualizar y estados de error/vacío. Android staging y iOS simulador compilan.
  Encabezado y comunidad revisados en simulador iOS con fixtures de desarrollo;
  revisión visual de Android, skeletons durante red lenta y campañas/ofertas
  con contenido pendiente. Compilación iOS para dispositivo aprobada y
  actualización instalada en el iPhone conservando `com.dc.vvn` y los datos
  existentes. Revisión del usuario pendiente; sin publicación por este ajuste.
- Historias: fotos de la actualización del día, una por negocio, vigentes 24 h.
  No son categorías. Fila horizontal sin título “Historias de negocios”.
  Reproducción de 8 s después de cargar imagen; pausa, cierre y “Ver negocio”.
  Toque lateral para avanzar o retroceder, pellizco o doble toque para ampliar
  y arrastre hacia abajo para cerrar a escala normal. El aro cambia de verde a
  gris para las publicaciones vistas. Guardar ese estado localmente por
  publicación, sin enviarlo como analítica.
- No repetir las historias como “Novedades de negocios” dentro del scroll.
- Si no hay fotos vigentes, mostrar un estado vacío compacto. Distinguirlo de
  la carga y los errores; no inventar historias ni usar categorías como si fueran
  publicaciones. Verificado en producción el 27 de noviembre: la novedad de
  Laboratorio Del Valle fue retirada (foto y texto vacíos, fecha nula) y la de
  Imperial cumplió 24 horas, por lo que `/feed` devolvía una lista vacía válida.
- Al volver a Descubre, consultar de nuevo la primera página del feed para
  incorporar novedades recién publicadas desde Mi negocio. No basta con retirar
  las que vencen del estado local. Conservar las historias anteriores y mostrar
  el error si falla la recarga; no consultar de nuevo ofertas ni blog por este
  cambio de visibilidad. Implementado en el ViewModel compartido de iOS/Android.
- Ofertas vigentes: carrusel con contenido de `/cupones` y acceso a la lista.
- Compartir oferta o cupón desde un ticket de la ficha o de Cupones reproduce
  el envío de la web: adjunta `cupon.png` de 1080 × 1080 mediante el menú nativo.
  La imagen conserva datos de la oferta y usa su foto cuando está disponible.
  En la ficha, a falta de foto usa el logo del negocio o su inicial.
  Si falla la exportación, el menú nativo recibe título, código si existe y
  negocio como texto. La acción conserva la instrumentación existente; analíticos
  generales reactivados el 7 de diciembre.
- Cards de ofertas (jerarquía confirmada el 1 de diciembre): conservar el fondo
  y colores originales del tema (`surface`, texto principal/secundario y borde
  verde tenue). Sin flecha, divisor ni texto “Ver promoción”. Orden del contenido:
  título original primero, con tamaño moderado de 22 pt/sp (title2
  iOS/titleLarge Android); precio o descuento debajo un poco menor, de 20 pt/sp
  (title3 iOS), mayor que la descripción. Descripción real
  en subheadline/bodyLarge semibold; nombre del negocio más grande que la revisión
  anterior (subheadline/bodyLarge semibold); vigencia en caption/labelSmall.
  No sustituir el título por la descripción ni duplicarlo cuando falta esta.
  El usuario rechazó los títulos de 34/32 y precios de 28 por excesivos;
  conservar la nueva escala moderada 22/20 y el nombre de negocio más grande.
  Compilaciones iOS/Android aprobadas, prueba de altura compacta y desplazamiento
  aprobada; capturas revisadas en `artifacts/offers-redesign/balanced-type/`.
  Versión instalada y abierta en el iPhone y emulador Android.
  Las etiquetas genéricas “Promo/Oferta/Cupón” no se presentan como precio;
  conservar el espacio de precio para alinear las cards. No inventar contenido.
  Ancho base 284 pt/dp, padding 14, separación 8. Título, precio, negocio y vigencia
  de una línea; descripción hasta tres líneas con truncamiento visible. Tocar
  conserva la navegación a la ficha. Respetar escala tipográfica.
- Altura de ofertas iOS: evitar la regresión del carrusel perezoso que medía la
  primera card corta y cortaba la siguiente. Usar altura intrínseca vertical y
  reservar el mismo número de líneas por bloque para mantener alturas iguales.
  El usuario descartó el fondo crema y una revisión anterior por excesiva altura;
  conservar composición compacta. `testOfertasCarruselSinRecorte` comprueba altura
  normal entre 180 y 230 pt, igualdad de alturas y límites después de deslizar.
  Esta revisión está implementada y compilada en SwiftUI/Compose. Prueba nativa
  iOS aprobada con API local para ofertas cortas/largas y campos opcionales vacíos;
  alturas iguales después de deslizar. Capturas revisadas en
  `artifacts/offers-redesign/title-hierarchy/`. Instalada en el iPhone conservando
  datos y API de producción. Los bloques vacíos reservan altura visual y quedan
  fuera de accesibilidad. Confirmación del usuario: aplicar todos los cambios de
  Descubre y sus cards también en Android; mantener ambas plataformas alineadas.
- Avisos de la comunidad: provienen del feed, independientes del blog.
- “En la comunidad” presenta avisos en un swimlane de desplazamiento horizontal,
  con tarjetas compactas y vista parcial de la siguiente. Tocar una tarjeta
  abre el aviso completo en una hoja nativa; no perder el contenido por el
  resumen de la tarjeta. Mantener orden y contenido de API y el estado vacío
  cuando no haya avisos. Implementado en iOS y Android; compilación de ambas
  plataformas aprobada. Prueba XCTest de ancho de tarjeta, apertura, cierre y
  gesto horizontal aprobada con API local; interfaz y lectura del aviso revisadas
  también en emulador Android (tema oscuro). Versión instalada en el iPhone del
  usuario el 27 de noviembre de 2026. Capturas en `artifacts/descubre-style/`
  (ignoradas por Git). La API de staging usada para validar tenía un solo aviso;
  no se crearon avisos nuevos como parte de esta revisión visual.
- “Qué pasa en la zona”: carrusel compacto de publicaciones de `/blog`; portada,
  categoría y título de dos líneas, sin extracto. Lectura nativa completa desde
  `/blog/{slug}`; referencias `@venue` se muestran con nombres resueltos por API.
- Portadas del carrusel editorial en su proporción original 1.6:1; el usuario
  descartó la reducción de altura del 20 %. Imagen real completa y centrada,
  sin margen interior ni reducción adicional, sobre una copia de la misma imagen que llena el fondo desenfocada,
  con velo oscuro suave, como la web. El lector conserva su proporción 1.6:1.
  Sin pictogramas de sustitución. Implementado en iOS y Android, compilaciones
  aprobadas e instalado en el iPhone. Prueba de interfaz iOS de carrusel y lector
  aprobada con producción; revisión visual de la portada vertical completa sobre
  su fondo desenfocado. Capturas en `artifacts/editorial-blur/` (ignoradas por Git).
  La restauración posterior a 1.6:1 compiló en ambas plataformas y se instaló
  en el iPhone; las capturas anteriores conservan la variante de menor altura.
  Se retiró también el margen interior de 8 pt/dp que seguía encogiendo la
  imagen. Ambas plataformas compilaron y se actualizó el iPhone. XCTest y
  revisión visual confirmaron imagen completa ocupando toda la altura de la
  portada; capturas vigentes en `artifacts/editorial-original-size/`.
- Ajuste posterior solicitado: reducir solo el ancho de la card editorial un
  20 %, de 248 a 198.4 pt/dp (escalado de accesibilidad conservado en iOS).
  Imagen en proporción 1.6:1 y sin margen interior; texto y padding conservan
  su tamaño. El lector no cambia de tamaño. Compilaciones iOS/Android aprobadas
  y ajuste instalado en el iPhone.
- “Planes para el fin de semana”: sección independiente del blog. Actualmente
  muestra estado vacío: la API no tiene una agenda con fechas estructuradas.
  No reutilizar guías ni presentar eventos pasados como planes próximos.
- “Pasaporte VVN” muestra retos activos cuando la API habilita el piloto.
- Las secciones sin contenido conservan estado vacío o placeholder, EXCEPTO los
  swimlanes de destacados, patrocinados y emprendedores, que deben desaparecer completamente.

### Aros del carrusel de historias

Los aros deben dibujarse dentro de sus límites y conservar 4 pt/dp de margen
vertical dentro del scroll horizontal. iOS usa strokeBorder para que el trazo no
sobresalga y se recorte; Android conserva el borde interior. Los nombres reservan
dos líneas en ambas plataformas para que una etiqueta larga no altere la altura
del carrusel ni se corte al desplazarlo. Se conserva el recorte circular de las
fotos, el estado visto/sin ver y la navegación al visor.
Compilaciones nativas iOS dispositivo y Android aprobadas. Revisada una
previsualización SwiftUI aislada en oscuro con placeholders y nombres de una
y dos líneas: aros dentro de la fila y etiquetas completas. Falta validación
del usuario con las fotos reales y revisión visual Android.

## Pasaporte VVN (plan aprobado)

Presentación nativa integrada el 6 de diciembre: libreta en Descubre y detalle,
solo PASAPORTE en la cabecera impresa, sellos con el nombre del negocio dentro,
sin números ni Pendiente. Descubre usa una sola fila de sellos pequeños
(68 pt/dp) con scroll horizontal en la mitad derecha, nombre/premio/progreso
a la izquierda y botón Ver pasaporte abajo a la derecha, fuera de ese scroll.
Con texto de accesibilidad se permite apilar las dos columnas. El usuario
validó esta composición de Descubre en su iPhone. Desde el 8 de diciembre (PR #5,
propuesto, pendiente de compilar y revisar) la lista Pasaportes de negocios reutiliza
esa misma portada por reto: nombre del negocio bajo el título y tira de sellos
«Compra N» (`target` sellos, `progress` marcados; `PassportChallenge.coverStamps`).
El acceso Pasaportes de negocios
debajo usa una tira compacta del mismo papel beige y textura de la libreta, sin cubierta verde ni línea fina interior,
solo título y chevrón, que abre la misma lista existente. El usuario rechazó
la fila verde con icono y subtítulo por apartarse del diseño. Detalle: tres columnas aunque haya solo dos negocios, nuevas filas
hacia abajo y sin scroll horizontal; una columna con texto de accesibilidad.
Compra elegible separada de las instrucciones, premio/lugar/fecha legibles y QR
conservado. Modo oscuro grafito con texto neutro; verde para progreso, sellos
conseguidos y acción. Ajuste tras captura: quitar por completo las rayas/costura
lateral; papel con grano sutil y capas, cubierta diferenciada, esquinas contenidas
y borde fino. Alineación de Descubre según la referencia lateral del usuario;
carga de detalle centrada; títulos de
instrucciones, sellos y premio reforzados. Premio sin icono. Progreso en cápsula
verde oficial #1A7A1A con texto blanco, también en oscuro. Compilaciones nativas
aprobadas y componentes SwiftUI revisados con datos de muestra en simulador
(tarjeta clara y detalle oscuro). Actualización instalada sobre VVN en iPhone 16;
revisión visual del usuario y visual Android pendientes.
Ver [PASAPORTE_VVN.md](PASAPORTE_VVN.md).

Corrección vigente del admin tras el error 42723: la base compartida ClickLocal
ya incluye las tablas privadas y RPC del Pasaporte. El panel se adaptó a
`vvn_passport_admin(p_brand,p_op,p_args)`, `list|save`, `participants` y versión
MD5. La migración local `20261203040552_vvn_passport_admin.sql` fue retirada por
incompatibilidad; no ejecutar ni sustituir la función existente. Este contrato
publica al guardar según fechas, sin borradores ni pausa. Una vez iniciada la
ruta, solo permite cambiar nombre y ampliar vigencia. Estas reglas sustituyen
la descripción administrativa anterior de abajo. Revisión remota de solo lectura,
40 pruebas del ajuste y compilación local aprobadas, sin cambios de base ni
despliegue. Ver `../ClickLocalWebApp/docs/pasaporte-admin.md` desde la raíz de apps.

Implementado localmente para el piloto. El pasaporte general reúne negocios del
directorio aprobados por VVN, incluidos los de plan gratuito. Vive en Descubre
con reto activo, premio, vigencia, progreso y acceso a la ficha de cada negocio.
«Ver pasaportes de negocios» abre la lista de retos personalizados de negocios
Pro, accesibles también desde cada ficha. Cada reto muestra su premio, las
compras elegibles, la vigencia y el progreso del vecino.

- Admin general implementado localmente el 2 de diciembre en ClickLocalWebApp:
  `/admin/pasaporte`. Borradores con participantes VVN gratuitos o Pro, compra
  elegible, meta, premio, responsable y fechas inclusivas de México. Publicación
  explícita, una ruta activa/programada por marca, pausa/reanudación y reglas
  fijas después de publicar. Migración `20261203040552_vvn_passport_admin.sql`
  sin aplicar remotamente. La revisión encontró ausente el endpoint de Pasaporte
  en las ramas actuales de VVN-API: la configuración administrativa no habilita
  operación móvil ni emite sesiones de caja. Contrato y evidencia en
  `../ClickLocalWebApp/docs/pasaporte-admin.md` desde la raíz de apps.
- Decisión del 2 de enero de 2027: hasta 3 rutas generales vigentes a la vez, sin
  repetir negocios entre ellas. Un negocio Pro puede estar en una y tener además su
  propio pasaporte. Descubre muestra en grande la primera ruta de la API y las demás en
  filas con un círculo por sello (texto si son más de 5); cada fila abre su pasaporte.
  Publicar esta versión antes de aplicar en la base `20270102073000_passport_simultaneous_routes.sql`
  (repositorio web): las versiones anteriores solo muestran la primera ruta.
- Para el piloto, una ruta general con tres negocios, un reto Pro y un premio
  alcanzable por reto. El general suma un sello por negocio distinto. El
  personalizado suma por compras elegibles repetidas en el mismo local. Una
  compra puede sumar a ambos retos con una sola confirmación.
- En caja, el vecino muestra un QR temporal de un solo uso. El negocio lo
  escanea en **Mi negocio → Validar compra**, revisa las condiciones y confirma
  tras comprobar el cobro. VVN-API registra una sola validación y los sellos
  elegibles. Un reintento recupera el resultado sin duplicar sellos. El vecino
  ve el avance y el comercio conserva el historial.
- Al completar un reto, **Canjear beneficio** genera un QR distinto de un solo
  uso que el comercio valida. Antes de publicar, indicar quién entrega el
  premio, dónde se canjea y hasta cuándo.
- Un comercio gratuito autorizado tendrá acceso limitado a validar compras y
  canjes del pasaporte general desde su dispositivo vinculado. El permiso de
  editar la ficha sigue sujeto a las reglas de Mi negocio. Configurar un reto
  propio requiere Pro vigente.
- Mi negocio vinculado muestra siempre el acceso «Pasaporte VVN», sin depender
  del catálogo público ni de que existan retos. Dentro, «Crear pasaporte VVN»
  depende de `can_configure` validado por API; los errores del servicio se
  muestran con reintento en vez de ocultar el acceso. Corregido en iOS/Android
  el 2 de diciembre; ambas compilaciones de producción debug aprobadas e iOS
  instalado y abierto sobre la app existente. Creación real pendiente: la
  consulta pública de `/pasaporte` devolvió HTTP 404 en esta revisión.
- Revisión visual posterior en el iPhone vinculado: el acceso existía y era
  pulsable, pero su texto suelto no parecía una sección. Se presenta como tarjeta
  nativa en ambas plataformas, con título, explicación y flecha, siguiendo las
  opciones de Mi negocio. La comprobación inicial de presencia pasó en el
  dispositivo; validación de la tarjeta y apertura en curso.
- Diseñar primero Descubre, el detalle general, la lista y el detalle de retos
  Pro y el flujo de caja. Validar en iOS y Android por separado una compra que
  sume a ambos, su reintento y un canje completo.
- El check-in se retoma una vez terminado Pasaporte. La primera etapa validará
  por ubicación las visitas, incluidas las que no generen compra, y avisará al
  negocio en el dispositivo asociado de Mi negocio, en tiempo real si es viable.
  La segunda etapa usará QR en vivo desde la app. No iniciar trabajo de check-in
  durante la iteración del Pasaporte.

## Zona emprendedores: exclusiva de Descubre

- Confirmado por el usuario: negocios exclusivos de este tab y sección; no
  aparecen en Explorar. Registros propios en `vvn_entrepreneurs`, sin insertar
  venues ni reutilizar IDs como fichas normales. El alta es desde el admin.
- Carrusel “Zona emprendedores”, con tarjetas del mismo ancho que una columna
  del directorio/destacados: `(ancho disponible - 44) / 2`, proporción 4:3,
  esquinas de 18 y separación de 12 pt/dp. Diseño confirmado por referencia del
  usuario: imagen arriba, nombre semibold y descripción secundaria debajo, ambos
  de una línea con truncamiento. Usar nombre y descripción configurados en admin,
  sin textos comerciales inventados ni contenedor adicional alrededor del texto.
  La proporción 4:3 corresponde a la imagen; la altura total incluye los textos.
  No inventar plaza, estado abierto/cerrado, ofertas o calificaciones.
  Revisión de este diseño: compilaciones iOS dispositivo y Android aprobadas;
  prueba nativa iOS de ancho/altura con textos, sheet y exclusión de Explorar
  aprobada con API local. Capturas en `artifacts/entrepreneurs/reference-design/`.
  Instalada en el iPhone 16; apertura automática impedida por teléfono bloqueado.
  El error de esquema observado el 30 de noviembre queda documentado al final;
  la consulta pública del cierre del 1 de diciembre ya respondió correctamente.
- Tocar abre una hoja nativa con imagen completa, nombre, descripción en texto
  plano con párrafos y contactos opcionales (WhatsApp y enlace HTTPS). Cerrar
  conserva el scroll. Si vence mientras está abierta, deshabilitar contactos.
  No abre `/venues/{id}` ni registra métricas de venue o eventos nuevos.
- Admin: `/admin/emprendedores`, enlazado desde el panel y las otras secciones
  de Descubre. Alta, edición, activar/desactivar, eliminar, orden y vigencia.
  Nombre hasta 140 caracteres; descripción hasta 10,000; imagen JPG/PNG/WebP
  hasta 5 MB o URL HTTPS; WhatsApp con código de país (11–15 dígitos); enlace
  de contacto HTTPS sin credenciales. Alta desactivada por defecto. Horas del
  formulario en Ciudad de México. Conservar campos e imagen elegida ante errores.
- Imágenes subidas por el servidor al bucket `blog-media`, bajo
  `entrepreneurs/{id}/{uuid}.webp`, optimizadas hasta 1600 px. Si falla guardar,
  retirar solo la imagen recién subida; no borrar fotos anteriores al editar.
- API: `GET /descubre` incluye `entrepreneurs` con `visible`, `items`, `total`
  y `next_cursor`. Cursor independiente `entrepreneurs_cursor`. Solo marca del
  despliegue y contenido activo/vigente; hasta 200 filas, páginas de 6 por defecto
  y máximo 20. Omitir toda la sección sin contenido; respetar ocultación del admin.
  Lectura por VVN-API, nunca Supabase directo desde las apps. Sin datos de prueba
  como recuperación ante fallos ni como contenido de producción.
- Orden: novena sección, ID `entrepreneurs`; orden inicial después de destacados.
  Una configuración antigua completa de ocho secciones conserva su orden y
  agrega la nueva al final. El admin nuevo guarda las nueve. API antigua sin
  este contenido sigue siendo compatible con las nuevas apps (sección omitida).
  Las apps anteriores ignoran el campo/ID nuevo. Requiere distribuir esta versión
  una vez; las siguientes altas/ediciones/órdenes se aplican al recargar y hasta
  60 s de caché, sin recompilar. Paginación no mueve el orden ni la visibilidad.
- Migración canónica en web/admin, copia idéntica en API:
  `20261130055601_entrepreneurs_discover.sql`. Aplicada solo a `vvn-pruebas` por
  esta tarea. RLS de operador por marca, marca inmutable y acceso anon denegado.
  Pruebas SQL de aislamiento, escritura propia/ajena, validaciones y transición
  8/9 con rollback; cero registros sintéticos persistidos.
- Implementación local en SwiftUI/Compose y KMP. API: 200 pruebas, tipos y build
  aprobados; admin: 54 pruebas relacionadas, tipos y lint aprobados. Navegador
  con componentes reales y acciones en memoria: alta, activación, edición,
  mover/ocultar/guardar el orden, error de validación conservando el formulario
  y reintento aprobados. El build global del admin conserva el pendiente de
  configuración de servidor Supabase en webhooks existentes.
- iOS compiló para dispositivo y simulador. XCTest con API aislada en memoria
  aprobó dimensiones 4:3/ancho, apertura/cierre de hoja, párrafos, presencia de
  contactos y separación de Explorar; sin tocar contactos ni enviar POST.
  Se fijó `.contentShape(.rect)` para que la card sea tocable aun sin imagen
  cargada. Capturas en `artifacts/entrepreneurs/ios-approved/` (ignoradas por Git).
  Android: dimensiones 4:3/ancho verificadas en emulador, hoja con imagen/texto/
  contactos, cierre y exclusión de Explorar aprobados; sin tocar contactos.
  Núcleo: 186 pruebas aprobadas y una integración opcional omitida.
  El primer intento de instalación falló por conexión CoreDevice; quedó superado
  por las instalaciones posteriores en el iPhone de las revisiones de este chat.
- Pendiente para habilitarlo en producción: aplicar migraciones pendientes,
  desplegar primero la API y después el admin nuevo, y distribuir las apps.
  No guardar un orden de nueve desde el admin nuevo mientras la API publicada
  siga validando estrictamente ocho. Esta tarea no publicó ni modificó datos
  de producción. Analíticos siguen pausados, sin cola de eventos.

## Destacados y patrocinados: integración nativa

- Destacados: selección dinámica desde el admin; misma card del directorio;
  tocar abre ficha nativa. Su posición inicial es después de historias, antes de
  ofertas; el orden de secciones puede cambiar desde el admin.
  Ancho igual a una columna de Explorar: `(ancho disponible - 32 - 12) / 2`,
  proporción 4:3. Se eliminó el ancho fijo de 232 pt/dp; conservar el carrusel
  horizontal y adaptar el tamaño a cambios del ancho disponible. Ajuste del
  28 de noviembre compilado en iOS y Android staging, instalado en el iPhone.
  XCTest comparó ancho y alto contra una card real de Explorar con tolerancia
  de 1 pt y pasó; capturas en `artifacts/discovery/matched-*.png`.
- Patrocinados: swimlane independiente, inicialmente después de las promociones;
  su posición puede cambiar desde el admin. Puede incluir
  venues, renta/venta de inmuebles, encuestas u otros contenidos con destino
  propio. Identificar cada card como “Patrocinado”. No mezclarlos con destacados.
  Ancho ajustado de 268 a 241.2 pt/dp (10 % menos) en iOS y Android.
  Portada vigente: 5:3 (144.68 pt/dp con ese ancho), un 20 % más alta que la
  variante 2:1 para dar protagonismo a la imagen después de compactar el texto.
  Mantener ancho de 241.2 pt/dp, título de una línea y sin CTA en la card.
  Ampliación de portada compilada en Android/iOS e instalada en el iPhone;
  revisión visual del usuario pendiente. Padding
  interior 10 y separación entre textos 6. Tipografía conservada; la imagen
  sigue completa sobre su fondo desenfocado. Reemplaza el primer recorte de
  altura del 10 %, que el usuario percibió insuficiente. Skeleton de paginación
  con el mismo ancho y altura ajustada. Android staging e iOS dispositivo
  compilan; segundo ajuste instalado en el iPhone conservando identificador y
  datos. Usuario confirmó la reducción de altura. Ajuste posterior: título en
  una sola línea con elipsis y sin texto de CTA dentro de la card; mantener
  etiqueta “Patrocinado” y toda la tarjeta tocable. El toque abre una hoja
  nativa similar al lector del blog, con imagen arriba, título completo y texto
  del admin sin truncar ni interpretar HTML. El destino original y `cta_label`
  quedan como botón dentro de la hoja. Cerrar conserva el scroll de Descubre;
  la acción se deshabilita si la campaña deja de estar vigente.
- Descripción de patrocinados: `body`, texto plano con párrafos, hasta 10,000
  caracteres; nuevo campo “Texto del detalle” en el admin, validado en servidor
  y base. Se entrega en `/descubre`, sin endpoint adicional ni Supabase directo
  desde las apps. API anterior sin el campo muestra solo imagen/título, sin
  inventar descripciones. Migración canónica de web/admin y copia idéntica en API:
  `20261130050725_sponsored_campaign_body.sql`. Aplicada y validada únicamente en
  `vvn-pruebas` con rollback de datos sintéticos; producción y despliegue de
  API/admin pendientes. Android compila; núcleo: 180 pruebas aprobadas y una
  integración opcional omitida; API: 190 pruebas, tipos y build aprobados; admin:
  16 pruebas, tipos y lint aprobados. Build completo del admin pendiente por
  falta de configuración local de servidor de Supabase; la configuración pública
  de staging no cubre los webhooks existentes. Compilación y prueba de interfaz
  iOS: compilación de dispositivo aprobada y actualización instalada en el
  iPhone conservando identificador y datos; XCTest aprobado con una campaña
  real: apertura/cierre de hoja y regreso al carrusel, sin tocar destino ni
  enviar analíticos. Captura en `artifacts/sponsored-detail/` (ignorada por Git).
  Descripción con párrafos revisada en contrato/SQL; aún pendiente visualmente
  con API que entregue `body`. Revisión visual Android pendiente.
  Evitar compilar dispositivo y simulador simultáneamente cuando
  ambos regeneran VvnKit: se cruzaron sus archivos generados de SKIE. Framework
  limpiado y reconstruido de forma secuencial con éxito.
- Nueva métrica: `sponsored_detail_open`, con `meta.campaign_id` y plataforma
  nativa en `/track`. Se registra por cada interacción que abre el detalle,
  incluidas reaperturas; no por cerrar o recomponer. Independiente de impresión
  y clic al destino. Rechazar campañas ajenas, ausentes, inactivas o vencidas.
  Servirá para un reporte futuro por campaña; ese reporte aún no se construye.
  Envío reactivado por solicitud del 7 de diciembre junto a los analíticos
  generales. Requiere API compatible con el evento nuevo; no inferir ni rellenar
  aperturas históricas desde los clics.
- Admin define selección/contenido, orden, activación y vigencia. No hardcodear
  selecciones, campañas ni destinos en las apps.
- Si no hay contenido activo y vigente, omitir TODO el swimlane: sin título,
  placeholder, card vacía ni espacio reservado. Contrato de API: `visible:false`.
- Medir impresiones al hacerse visible una card, aperturas de ficha desde
  destacados y clics a destinos de campañas. Descargar un listado no cuenta como
  impresión. La apertura atribuida no duplica el contador normal de venue_view.
- Implementado en VVN-API: `GET /api/v1/descubre` devuelve `featured_venues`,
  `sponsored` y `plazas`; cada lista incluye `visible`, `items`, `next_cursor` y
  `total`. Sus tablas también se comprobaron en producción y el endpoint
  publicado respondió 200 con el contrato esperado el 27 de noviembre de 2026.
  Consultar `../VVN-API/specs/DISCOVER.md` para el contrato y los eventos
  `featured_impression`, `featured_open`, `sponsored_impression`, `sponsored_click`.
  El panel ya está integrado y desplegado en la web: `/admin/destacados` y
  `/admin/patrocinados`, con selección/contenido, orden, activación y vigencia.
  Las apps ya consultan la ruta; compilación de ambas plataformas aprobada
  e integración instalada en el iPhone. Destacados comprobados con producción
  y patrocinados con respuesta local aislada, sin crear campañas. API PR #1 y web PR #117 fusionados;
  Vercel reportó despliegues correctos, verificados el 27 de noviembre de 2026.
  Reglas del panel: `../ClickLocalWebApp/docs/descubre-admin.md`.

## Orden configurable de Descubre

- Implementación local del 29 de noviembre de 2026. El admin `/admin/descubre`
  guarda un orden común para toda la marca y ambos fraccionamientos; las apps
  reciben `section_order` de `/descubre`, sin consultar Supabase directamente.
- IDs estables y orden inicial: `stories`, `featured_venues`, `entrepreneurs`, `offers`,
  `sponsored`, `community`, `posts`, `weekend_plans`, `passport`. El encabezado
  se mantiene fijo. La posición de destacados/patrocinados descrita arriba es
  el orden inicial, no una posición fija obligatoria.
- KMP normaliza la lista: ignora IDs futuros desconocidos, elimina duplicados y
  añade secciones conocidas faltantes al final. API anterior sin campo usa el
  orden inicial. iOS y Android renderizan ese mismo estado con IDs estables.
- Orden y visibilidad son independientes: destacados/patrocinados sin contenido
  vigente se omiten completamente, también del espaciado. Las demás secciones
  conservan sus estados vacíos/placeholder. No altera el orden de las cards.
- Los errores, carga y paginación de historias acompañan esa sección al moverla.
  Una recarga de `/descubre` actualiza el orden; un fallo conserva el último en
  memoria. Paginar cards no reordena las secciones a mitad de una visita.
- Confirmación del 29 de noviembre: el orden de Descubre depende de la API.
  Al volver al tab se consulta `/descubre` y se aplica su `section_order`.
  Tras la publicación informada por el usuario, la consulta pública de producción
  confirmó `section_order` con los ocho IDs en el orden inicial. El contrato de
  orden remoto ya está disponible en producción; esta comprobación no acredita
  instalación de las apps ni validación visual del panel.
- Migración de layout aplicada y verificada solo en `vvn-pruebas`; API/admin y
  vistas nativas implementados localmente. Compilaciones Android staging e iOS
  simulador aprobadas. Pruebas compartidas cubren compatibilidad, normalización,
  visibilidad, recarga y conservación del orden en error/paginación. En esta
  tarea: 177 pruebas JVM aprobadas y una integración opcional omitida; los
  reportes iOS anteriores no cuentan como pruebas ejecutadas en esta iteración.
- Esta ampliación requiere desplegar API/admin y distribuir una actualización
  inicial de ambas apps. Después se reordena desde admin, al recargar y renovar
  la caché de hasta 60 s. No se publicó ni instaló esta versión por esta tarea.
  Actualización posterior: usuario informó publicación y se verificó el campo
  de orden en API de producción. Se compiló ProductionDebug y se instaló en el
  iPhone del usuario conservando `com.dc.vvn`, sobre la app existente y con base
  de API de producción comprobada. Prueba manual del usuario, distribución
  Android y comprobación del panel publicado pendientes de verificar.
  Prueba visual nativa del orden personalizado pendiente; el panel sí se comprobó
  en navegador contra una base ficticia local.

Cierre coordinado del orden configurable: 29 de noviembre de 2026.
Consultar [ITERATION_LOG.md](ITERATION_LOG.md) para alcance, evidencia y pendientes.

## Criterios de validación

- Compilar ambas plataformas y revisar la interfaz real; no afirmar que un mockup
  representa una vista implementada.
- Usar contenido real de API para comprobar integración. Las pruebas unitarias
  usan datos sintéticos. Los cambios de base se verifican primero en staging.
- Conservar cargas, errores y reintentos independientes por fuente de contenido.
- No considerar errores de red como listas vacías exitosas ni publicar datos
  privados en los DTO.

## Analíticos de las apps: reactivación general del 7 de diciembre

- El 6 de diciembre el usuario reactivó únicamente **vistas de ficha de negocio**
  además de las aperturas de push autorizadas por separado. Abrir una ficha por
  enlace cuenta igual que un tap dentro de la app. No contar una apertura por
  link ni enviar sus UTM como analítica; contexto de enlaces sigue local.
- Desde la solicitud explícita del 7 de diciembre, ambas apps usan
  `makeRepository`, con `analyticsEnabled = true` y
  `venueViewsEnabled = true`. La vista usa el contrato existente
  `POST /api/v1/stats/venue`, `{venueId, kind: "view"}`, después de carga exitosa
  y cuando el detalle es visible. Conserva deduplicación por negocio dentro de
  la instancia del detalle, sin duplicar por retry/onAppear. Resolver un enlace,
  un error de carga o una ficha no visible no añaden conteo.
- App open, tabs, búsquedas, contactos, delivery, promociones, destacados y
  patrocinados vuelven a habilitarse donde ya estaban instrumentados. La cola
  común es temporal en memoria, sin reintentos tras fallos ni reconstrucción de
  eventos descartados durante la pausa. No se agregan eventos de apertura por
  enlace ni se envían sus UTM. Push conserva consentimiento y cola separados.
- La reactivación modifica la fábrica compartida, sin cambios de API, migraciones
  ni datos históricos. Requiere nuevas builds. La comprobación con Gradle quedó
  bloqueada por permisos de caché; falta validar la ejecución en ambas plataformas.
  Aviso público, manifiesto y declaraciones de tienda siguen en revisión.
- Se usa el endpoint existente; este cambio no modifica API, datos históricos,
  migraciones ni medición web. Validación: cinco pruebas seleccionadas de cola,
  pausa y resolución/vista por enlace aprobadas; APK ProductionDebug y build
  iOS para dispositivo compiladas. Firma APK e iOS verificadas. Actualización
  instalada en iPhone DC16 sin desinstalar. El usuario abrió Súper Cantera desde
  un enlace y se comprobó en producción un `venue_view`, plataforma `ios`,
  el 6 de diciembre a las 23:41:54 CDMX, sin evento adicional por link entre
  sus eventos recientes. Android físico sigue pendiente.
- La pausa no bloquea lecturas ni publicaciones del propietario. Las
  valoraciones enviadas explícitamente son escrituras de producto y mantienen
  su comportamiento; no se sustituyen por votos simulados.
- Validación: JVM 154 aprobadas y una integración omitida; simulador iOS 146
  aprobadas. iOS para dispositivo y Android staging/producción compilados;
  staging actualizado en el emulador. El emulador se cerró antes de instalar
  producción: esa instalación sigue pendiente. La pausa se instaló en el iPhone
  al reconectarlo, junto con los acentos verdes de Descubre, el 27 de noviembre.
  Las versiones anteriores en otros dispositivos siguen pudiendo emitir eventos hasta
  actualizarlas; este cambio no es un interruptor remoto del servidor.

## Estado al cierre del 27 de noviembre de 2026

El cierre documentado en [ITERATION_LOG.md](ITERATION_LOG.md) incluye cambios en
apps, API y admin web. Posteriormente se confirmó el endpoint de Descubre
y sus tablas en producción, y se conectaron ambos swimlanes nativos.
Las validaciones registradas corresponden al trabajo de esta iteración; no son
una certificación de otros cambios locales concurrentes.

Los dos swimlanes nativos consultan `/descubre` al entrar y al refrescar Descubre.
Destacados reutiliza la card de Explorar y patrocinados distingue destinos de
negocio (ficha nativa) y URL HTTPS (navegador/Custom Tabs). Se respeta `visible:false`
sin encabezado ni hueco; paginación independiente y eliminación local al vencer,
sin esperar al siguiente minuto. Fallos conservan el contenido anterior y ofrecen
reintento independiente del feed, ofertas y blog. Plazas se resuelven desde el
payload, sin exigir abrir Explorar primero. Se atribuyen impresiones solo cuando
las cards intersectan el viewport, deduplicadas por visita; abrir un destacado
no duplica la vista normal de la ficha. Las cuatro métricas siguen sujetas a la
pausa global de analíticos y no se envían durante estas pruebas. Los planes
del fin de semana siguen pendientes. El Pasaporte VVN tiene su plan aprobado
en este documento. Consultar CURRENT_CONTEXT.md para el estado de implementación.

### Validación de swimlanes (27 de noviembre de 2026)

- Núcleo: 164 pruebas aprobadas en JVM y una integración opt-in omitida;
  156 aprobadas en simulador iOS. Casos nuevos cubren visibilidad, orden,
  plazas, destinos, vigencia exacta, errores, paginación y pausa de métricas.
- Compilaciones iOS para simulador/dispositivo y Android staging aprobadas.
  Actualización instalada en el iPhone conservando `com.dc.vvn` y su vinculación.
- XCTest: destacado real de producción abre la ficha nativa; respuesta local
  aislada valida destacado y patrocinados con desplazamiento horizontal.
  Tres ejecuciones finales aprobadas, sin omisiones. Una comprobación anterior
  dependía del título de navegación; se reemplazó por la acción de compartir de
  la ficha para comprobar el destino realmente abierto.
- Producción devolvió dos destacados y patrocinados ocultos (`visible:false`).
  Las campañas de prueba solo existieron en memoria del servidor local; no se
  modificaron campañas ni datos de producción. El servidor no recibió POST
  durante la revisión; los analíticos siguen pausados.
- Capturas en `artifacts/discovery/` (ignoradas por Git). Android mostró ambos
  carruseles y abrió la ficha del destacado. La revisión visual final de
  patrocinados en Android queda pendiente: el emulador tuvo ANR con presión
  de memoria/CPU general y no completó el gesto tras reiniciar con 4 GB.
  No se registró esa revisión como aprobada. Se restauró su APK con la URL
  habitual de staging y se cerró el servidor local de pruebas.

## Calificar en Google Maps (28 de diciembre de 2026)

- Decisión del usuario: botón ancho con borde, estrella amarilla y flecha, dentro
  de Calificación y debajo de las estrellas de VVN, igual en web, iOS y Android.
  Las estrellas de Google quedaron descartadas; no se usan APIs de Google Cloud.
- Solo negocios Pro (`is_premium`) de VVN con el interruptor encendido en el admin.
  No usar `isPro`: también es verdadero en sueltos sin plan. La API entrega
  `google_review_url` o `null`; el núcleo (`GoogleReviewLink`) repite el gate y
  acepta únicamente enlaces https de Google.
- Al tocar se abre el enlace fuera de la app en iOS y en Custom Tab en Android, y
  se registra `google_review_tap` con el venue. No confirma que se dejó una reseña.
- Requiere publicar VVN-API PR #26; con una API anterior el botón no aparece.
- Toda el área del botón debe responder. En iOS, `clipShape` oculta el desborde de
  una foto con `scaledToFill`, pero no sus toques: si la vista es decorativa, usar
  `.allowsHitTesting(false)`, como `PlazaBanner`, para no tapar controles vecinos.
- Validación: Android `assembleStagingDebug` aprobado, sin probar el botón. iOS
  instalado en el iPhone 16 del usuario con un enlace provisional fuera del PR; el
  usuario confirmó que responde en las zonas que probó. Núcleo: 211 pruebas, 0
  fallas y 1 omitida, con los fixtures locales. Pendientes: probar en Android,
  modo oscuro y texto grande en ambas apps, y un enlace real.

## Pedidos a domicilio

- Paridad con web: VVN Pro muestra Rappi, DiDi Food y Uber Eats desde
  `contact.rappi_url`, `contact.didi_url`, `contact.uber_eats_url`. Respetar el
  gate Pro del núcleo y validar el host de cada plataforma; normalizar a HTTPS.
  No hardcodear negocios ni destinos en las apps.
- Un enlace válido: CTA “Pedir en [plataforma]” abre el destino. Varios enlaces:
  CTA “Pedir a domicilio” abre selector nativo; solo elegir plataforma abre URL.
  Puede coexistir con WhatsApp/website o mostrarse solo si no hay contacto.
  Con texto accesible, las acciones pueden apilarse verticalmente.
- Evento `delivery_tap` con entidad venue y `meta.delivery_platform`; reservar
  `meta.platform` para iOS/Android. Su envío vuelve a habilitarse con la
  reactivación general autorizada el 7 de diciembre; sin reconstrucción histórica.
- Diagnóstico: la web pública de Dany Pizza incluye Rappi y DiDi; la API pública
  los omitía tanto en rowToVenue como en toApiVenue. Corrección API en rama
  local `codex/delivery-cta`, commit `2f4cd37`, sin migraciones ni cambios de datos.
  183 pruebas API, tipos, build sintético y smoke aislado (144 contrato, 43
  aislamiento y 58 fallas/recuperación) aprobados. El usuario confirmó después
  el merge a producción. Verificación pública del 29 de noviembre: HTTP 200,
  entorno production, Dany Pizza Pro con `rappi_url` y `didi_url` informados y
  `uber_eats_url` nulo. Una respuesta inicial de caché aún omitía los campos;
  consulta nueva con cache MISS confirmó el contrato publicado. Esta revisión
  no desplegó código ni modificó datos.
- Apps: 174 pruebas JVM aprobadas y una integración opt-in omitida; compilaciones
  Android staging e iOS dispositivo aprobadas. Dos pruebas de interfaz iOS
  aprobadas con respuestas locales aisladas: CTA único sin otro contacto y
  selector nativo con varias plataformas. Capturas en `artifacts/delivery/`.
  Desplazamiento completo de la ficha real y regreso a Explorar aprobados en
  XCTest; versión final instalada en el iPhone el 29 de noviembre.
  API de producción confirmado. Diagnóstico del 29 de noviembre tras el reporte
  del usuario: la URL canónica de Dany Pizza respondía HIT con enlaces nulos,
  mientras una URL nueva daba enlaces válidos. Al vencer los 300 s respondió
  STALE y después HIT con Rappi/DiDi informados. No añadir parámetros aleatorios
  a la app para eludir la caché ni interpretar la consulta nueva como prueba
  de lo que recibe la app. Volver a abrir la ficha vuelve a consultar su URL.
  XCTest posterior con producción aprobado: buscar Dany Pizza en Explorar,
  abrir su ficha, ver “Pedir a domicilio” y mostrar Rappi/DiDi en el selector.
  Sin pedidos ni escrituras. La compilación instalada ya incluye el soporte;
  salir de la ficha y abrirla de nuevo para recibir la respuesta renovada.
  Confirmación final del usuario en su iPhone pendiente.

## Mi negocio: propietarios Pro

### Reglas confirmadas

- Entrada desde Más → Mi negocio en iOS y Android, sin agregar un tab público.
- Diseño de Mi negocio actualizado el 1 de diciembre: cabecera de ficha pública,
  tarjetas de navegación con título y descripción, superficies neutras y espacios
  consistentes. No usar texto verde: títulos, enlaces, acciones, edición y mensajes
  de éxito en tonos principales/secundarios neutros. Botones primarios neutros con
  texto de contraste; conservar rojo para errores y acciones destructivas. El tema
  neutro se limita al área del propietario y sus formularios. No altera permisos,
  secciones disponibles, validaciones, guardado, descartes ni credenciales.
- Compilaciones iOS dispositivo y Android aprobadas. XCTest verificó Más sin
  selector y entrada de Mi negocio sin vinculación; captura revisada en
  `artifacts/owner-neutral/`. Instalado y abierto en el iPhone y emulador Android.
  La revisión visual de dashboard/formularios con vinculación real queda para el
  usuario; no se fabricaron sesiones ni se modificaron datos privados para probar.
- Exclusivo de Pro (`is_premium` y vigencia no vencida), independiente de las
  reglas de visibilidad pública de una ficha. Vigencia nula: sin vencimiento
  programado. La fecha del admin se conserva como fecha UTC y se compara con el
  día vigente en America/Mexico_City; es válida hasta terminar ese día local.
- Un negocio por instalación y hasta tres instalaciones autorizadas por negocio,
  cada una con su QR, su nombre y revocación individual desde el admin. Sin
  cuenta, contraseña ni SMS. No identificar al dueño con número celular,
  identificador de visitante o token push.
- El admin genera el QR desde la ficha del venue: queda asociado a ese venue_id.
  QR secreto de un uso, válido 24 h. Crear otro cancela el pendiente. La app
  muestra nombre/portada antes de confirmar. Consultarlo no consume la invitación.
- Acceso para revisión de tiendas (diseño propuesto, pendiente de implementar):
  compartir con Apple y Google una URL estable y revocable. La página muestra
  instrucciones en inglés y emite un QR de un uso para cada intento, con el
  formato habitual y válido en el ambiente de la app enviada. Así se reutiliza
  el acceso desde la URL sin cambiar el contrato del QR de propietarios.
- Cada intento de revisión usa una ficha Pro sintética, aislada de las demás
  sesiones y del directorio, búsqueda, feed, ofertas y métricas públicos.
  Los revisores pueden guardar cambios en su ficha de prueba. La API asigna
  la ficha y restringe cada sesión a sus propios datos y archivos. La emisión
  se limita y puede revocarse. Las sesiones, fichas y archivos de prueba tienen
  caducidad y limpieza propias. No vincular un comercio real a la URL.
- Validación antes de enviar: abrir la misma URL dos veces, vincular desde
  iOS y Android, guardar y volver a leer en ambas sesiones, comprobar que
  ninguna ve los cambios de la otra y verificar que las fichas y promociones de
  prueba se excluyen de las rutas públicas. Probar también que el QR emitido
  no se canjea dos veces desde dispositivos distintos y que una URL revocada
  deja de emitir.
- Reinstalar, perder credenciales o cambiar de teléfono requiere un nuevo QR.
  Revocar desde el admin el teléfono anterior: ocupa uno de los tres lugares y
  revocarlo no afecta a los demás. Todos tienen los mismos permisos y pueden
  validar el Pasaporte.
- Vencer Pro o retirar el plan revoca todos los teléfonos; renovar no los restaura.
- El dueño publica al guardar. Puede cambiar nombre, categoría, descripción,
  contactos, ubicación y pin, horarios, logo/portada/galería, menú/productos,
  servicios, catálogo PDF, promociones/cupones y novedad del día.
- Admin conserva plan, pagos, asignación de plaza/fraccionamiento, destacados,
  patrocinados, visibilidad general, prioridad y datos internos del bot.
- Horarios admiten hasta tres intervalos por día y copiar a otros días; los
  rangos que cruzan medianoche mantienen la regla de spillover. Estado manual
  con horario: override hasta la próxima medianoche local. Novedad: hasta
  1,000 caracteres y vigencia de 24 h; galería: máximo 10 fotos; PDF: 80 MB.
- Interruptor «Abierto ahora / Cerrado ahora» al inicio de Mi negocio (iOS y
  Android). Muestra `effective_status` de la API y guarda `status` en el
  apartado `hours`. Con horario vence a la próxima medianoche local; sin horario
  queda fijo hasta el siguiente cambio. Si falla el guardado, vuelve a su estado.
  Requiere la API que acepta `status` (publicar API antes que la app).
- Guardado explícito por apartado. Enviar solo campos modificados, comprobar
  revisión y rechazar sobrescrituras si el contenido cambió en admin/bot.
  Reintentar una escritura confirmada no duplica contenido. Sin conexión se
  conserva la edición abierta, sin cola de publicación automática.

### Implementación y validación

- Implementado localmente: pantallas SwiftUI/Compose, QR, almacenamiento seguro,
  formularios por apartado, selección/recorte de imágenes, mapa y fechas nativas.
  KMP comparte formularios, contratos y reglas. Credenciales en Keychain
  ThisDeviceOnly / archivo cifrado con Android Keystore fuera de respaldos.
- API privada: `/api/v1/owner` y `/api/v1/owner/media`, siempre private,no-store.
  DTOs separados del directorio público. Las apps no llevan credenciales de
  operador ni de Supabase. PDF subido mediante URL temporal autorizada por API;
  lecturas de negocio y escrituras de contenido siguen pasando por VVN-API.
- Admin: generación/cancelación de QR, revocación, estado e historial reciente.
  Requiere `VVN_OWNER_ENVIRONMENT` explícito en el servidor que sirve el admin.
- Migraciones de propietarios aplicadas en vvn-pruebas y, por el usuario, en
  producción (ClickLocal). La verificación de solo lectura del 27 de noviembre
  confirmó las tres tablas privadas con RLS, owner_revision, los cinco triggers,
  las políticas de Storage y la RPC idéntica a staging; anon no puede ejecutarla.
  Cambios conciliados con el trabajo paralelo de VVN-API. Archivos en `{brand}/owners/{venue}/{uuid}`;
  imágenes en venue-media y PDF en venue-catalogs.
- Validaciones realizadas: compilación iOS/Android y pruebas del núcleo en JVM y
  simulador iOS; prueba de interfaz iOS de entrada y regreso y comprobación
  visual de la entrada Android; API con pruebas
  unitarias, smoke local y comprobaciones reales de canje, permisos,
  concurrencia, revocación, Pro y Storage usando registros sintéticos eliminados.
- Pendiente antes de publicar: escanear el QR con cámara en teléfonos físicos,
  revisar formularios completos con VoiceOver/TalkBack y comprobar propagación
  por las cachés/CDN de los despliegues reales. El emulador Android tuvo un fallo
  del sistema durante la comprobación visual; se recuperó mediante arranque en frío
  y se verificó después la apertura de Mi negocio y su acción de escaneo.
- Android (cambio local del 29 de diciembre, pendiente de build y prueba física):
  Mi negocio y Pasaporte abren una vista de cámara dentro de la app para leer el
  QR mostrado en otra pantalla. CameraX y ML Kit con modelo incluido reemplazan
  el Google Code Scanner descargado mediante Play Services. Pedir permiso de
  cámara al entrar y comprobarlo de nuevo al volver de Ajustes. No cambiar el
  contrato de acceso, previsualización ni canje. Comprobar el permiso, la vista
  previa, la lectura y el cierre en el Android físico antes de publicar.
- API y admin fusionados y desplegados; esquema de propietarios confirmado en
  producción. Esta verificación no generó QR ni modificó datos de producción.
  Falta confirmar el valor de VVN_OWNER_ENVIRONMENT en Vercel y realizar el
  recorrido real admin → QR → teléfono. Contrato y operación: `../VVN-API/specs/OWNER-ACCESS.md`.
- Diagnóstico posterior en iPhone (27 de noviembre): vinculación real en
  producción confirmada por auditoría; el usuario reportó que guardar la
  descripción dejaba el editor abierto sin mensaje y sin persistir contenido.
  Se actualizaron los errores de iOS para mostrarlos junto a Guardar, informar
  interrupciones y conservar el editor si falla la recarga. Compilación de
  simulador y dispositivo aprobadas; actualización instalada en el iPhone
  conservando el identificador existente. Causa de la escritura y validación
  del guardado en el teléfono pendientes; no registrar este ajuste de mensajes
  como solución confirmada de la persistencia.
- Historias, comprobación posterior del mismo día: foto de la novedad guardada
  en producción y entregada por `/feed`, imagen accesible (HTTP 200, WebP).
  Descubre no consultaba de nuevo el feed al regresar una vez cargado. Se corrigió
  la recarga al reaparecer en el núcleo compartido; prueba de regresión con
  publicación durante la ausencia y fallo de red conservando la historia.
  JVM: 153 aprobadas y una integración omitida; simulador iOS: 145 aprobadas;
  APK staging y app iOS para simulador/dispositivo compilados. Actualización
  instalada en el iPhone conservando su identificador y vinculación. Comprobación
  visual en simulador con producción: la historia publicada aparece primero en
  Descubre tras recargar; captura en
  `artifacts/owner-access/production-story-refresh.png` (ignorada por Git).
  Confirmación del usuario en el teléfono pendiente. El feed público conserva
  su política de CDN; esta corrección no modifica ni elimina esa caché.

### Evidencia de esta implementación (27 de noviembre de 2026)

- API: 178 tests unitarios, build staging y 580 comprobaciones HTTP reales de
  endpoints nuevos; script de acceso: 35 comprobaciones reales adicionales.
- Núcleo: JVM 151 pruebas aprobadas y una integración opt-in omitida; simulador
  iOS 144 aprobadas. APK staging y app iOS compilados. Prueba de navegación iOS
  aprobada; navegación Android comprobada en emulador tras arranque en frío.
- Capturas locales en artifacts/owner-access (ignoradas por Git).

## Ocultar secciones desde el admin

Ampliación local: `/admin/descubre` conserva las nueve posiciones y guarda por
separado `hidden_sections`. Ambas plataformas usan el filtro de `visibleSections`
de KMP, sin espacios para secciones ocultas. Ocultar conserva contenido y posición;
mostrar recupera la misma posición y sigue respetando visibilidad por contenido.
API anterior sin campo equivale a ninguna sección oculta; IDs futuros se ignoran.
La recarga actualiza la visibilidad, el error conserva la anterior y la paginación
no cambia el layout. Migración de visibilidad aplicada solo en staging (`vvn-pruebas`), con SQL/RLS
verificados con rollback. Pendientes migración de producción, despliegues y
distribución móvil. Pruebas compartidas: 183 aprobadas y una integración omitida;
compilación de núcleo iOS simulador y Kotlin Android staging aprobada.

## Registro histórico del 30 de noviembre: orden y ocultación

El registro actual tiene nueve secciones. `section_order` conserva todas y
`hidden_sections` expresa la ocultación independiente. API/admin aceptan filas
anteriores completas de ocho y agregan `entrepreneurs` al final al leerlas; la
configuración nueva se guarda completa de nueve. KMP filtra antes de renderizar
para iOS/Android, sin espacios; conserva el último layout ante error y paginación,
y aplica cambios en recarga. Mostrar respeta también vigencia/contenido disponible.
Restablecer prepara orden inicial/todas visibles y necesita guardar en admin.

Patrocinados usan `body` en su hoja, con destino/CTA dentro; emprendedores son
registros propios de Descubre y no venues de Explorar. Mantener analíticos
pausados. Las validaciones e instalaciones nativas informadas en otros trabajos
conservan su fecha y alcance; este cierre no las repite ni acredita instalaciones.

PR web #120 abierto al comprobarlo durante el cierre; no acredita publicación de
API/apps. Verificar migraciones del destino y publicar API compatible antes del
admin que guarda nueve; después distribuir apps. La última corrección SQL de
layout compara el array completo y sigue pendiente de repetición en staging por
confirmación expirada. Caché independiente hasta 60 s. Evidencia y limitaciones
de esta revisión en docs/ITERATION_LOG.md y en la guía del admin. Cierre solo
local/documental: sin datos, migraciones, despliegues, instalaciones ni merge.

## Incidente histórico de Descubre en producción (30 de noviembre de 2026)

- Consulta pública: `/api/v1/descubre` responde 500; `/api/v1/cupones` responde
  200. Logs Postgres confirman `column vvn_discover_layout.hidden_sections does
  not exist`, incluyendo la petición de diagnóstico de las 19:34 UTC. La API
  desplegada consulta esa columna y falla toda la respuesta conjunta de destacados,
  patrocinados y emprendedores. No es consecuencia del tamaño de las cards.
- Inspección de metadatos en producción: existe `vvn_entrepreneurs`, pero faltan
  `vvn_discover_layout.hidden_sections` y `vvn_sponsored_campaigns.body`. Hay una
  diferencia entre las migraciones que requiere el código y el esquema publicado.
  Diagnóstico de solo lectura: no se aplicaron migraciones ni cambios de datos.
- Para reparar, reconciliar primero el esquema actual: la migración de
  emprendedores redefine `private.valid_discover_hidden_sections` para nueve IDs,
  por lo que no ejecutar a ciegas la migración anterior de visibilidad que crea
  esa función y limita a ocho. Conservar su definición de nueve al añadir la
  columna y restricción faltantes. Verificar `/descubre` después de la corrección.

## Estado público comprobado al cierre del 1 de diciembre de 2026

- `GET https://api.vivevallenorte.com/api/v1/descubre` respondió 200 con `ok:true`,
  nueve IDs de `section_order`, `hidden_sections` y las tres listas independientes
  de destacados, patrocinados y emprendedores. En esa consulta había contenido en
  las tres; no hardcodear ese orden ni cantidades. El error 500 del 30 de noviembre
  no sigue vigente en la última comprobación. Esta tarea de cierre solo lo leyó,
  no reparó ni modificó el esquema de producción.
- No deducir de este 200 que todas las migraciones pendientes de admin, `body` o
  analíticos estén conciliadas en el historial de producción. Verificar el esquema
  y el historial antes de aplicar cualquier migración. La definición de visibilidad
  de nueve IDs debe conservarse; no ejecutar a ciegas una versión antigua de ocho.
- Última revisión instalada en iPhone y emulador Android: promociones 22/20 para
  título/precio, negocio ampliado; emprendedores con foto/nombre/descripción;
  Mi negocio con textos neutros; Más sin selector. La revisión manual de las
  pantallas de propietario con vinculación real queda para el usuario.
- Analíticos móviles siguen pausados y sin cola diferida. No hay distribución
  App Store/Play Store, migraciones ni despliegues autorizados por este cierre.
