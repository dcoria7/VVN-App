# Contexto vigente de las apps VVN

Cierre: 1 de diciembre de 2026, America/Mexico_City. Leer primero al retomar,
junto con [AGENTS.md](../AGENTS.md), [PRODUCT_RULES.md](PRODUCT_RULES.md) y
[ITERATION_LOG.md](ITERATION_LOG.md). Este resumen expresa las decisiones
vigentes; las evidencias antiguas conservan su fecha y alcance.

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
  bundle de producción `com.dc.vvn`. No borrar la vinculación del propietario.
- **Analíticos móviles pausados**, sin transmitir ni acumular eventos. La fábrica
  `makeRepository` en `SwiftInterop.kt` usa `analyticsEnabled = false`. Reactivar
  únicamente por solicitud explícita del usuario; recordar la pausa al retomar
  y cerrar pruebas. Votos y publicaciones voluntarias siguen siendo acciones de
  producto; no son eventos analíticos que deba suprimir la pausa.

## Navegación y diseño

- Tabs: Descubre, Explorar, Más. Cupones se abre desde “Ver todas” en ofertas.
- Explorar conserva buscador y selector Capital Norte / Valle Imperial,
  persistencia de selección y separación entre respuestas de cada zona.
  Más ya no incluye selector: Mi negocio, ayuda y versión de la app al pie.
  En Ayuda, Aviso de privacidad va inmediatamente debajo de Preguntas frecuentes.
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
- El visor de historias usa toque lateral para navegar, pellizco o doble toque
  para ampliar y arrastre hacia abajo para cerrar. El aro gris identifica una
  historia vista y se conserva localmente por publicación.
- Avisos y blogs abren lectura completa nativa. Cerrar preserva el carrusel.
  Planes conserva su estado provisional a la espera de una agenda estructurada.

## Próxima iteración: Pasaporte VVN

- Plan aprobado, pendiente de diseño e implementación. Descubre muestra el
  pasaporte general. Los retos personalizados de negocios Pro tendrán su propia
  lista y acceso desde la ficha. El placeholder actual sigue vigente en las apps.
- Empezar por el diseño en iOS y Android y la validación de compra y canje desde
  el dispositivo autorizado en Mi negocio. Ver [reglas del Pasaporte](PRODUCT_RULES.md#pasaporte-vvn-plan-aprobado).
- Empezar check-in después de terminar Pasaporte. La primera etapa usará
  ubicación y la segunda usará QR en vivo desde la app.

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

- Ficha continua con portada original, unión curva al cuerpo y separadores
  discretos; no envolver cada sección en cápsulas independientes.
- Palabras clave completas, en filas adaptables sin scroll horizontal ni límite
  artificial de seis. Galería de tres columnas y previsualización completa con
  gestos documentados. No simular imágenes, horarios, estrellas ni votos.
- WhatsApp usa CTA de ancho disponible, márgenes 16, altura base 48 adaptable,
  icono 20 y texto 16 semibold. Conservar atribución y destinos seguros.
- Horario efectivo considera zona horaria y overrides; núcleo compartido es la
  autoridad de apertura y vigencia. Mantener las reglas completas de intervalos,
  valoración y frescura de PRODUCT_RULES.md y las pruebas del núcleo.
- Pedidos a domicilio usan enlaces configurados y validación de destinos.
  Conservar la detección/selección de alternativas y fallback por plataforma;
  no inventar enlaces de delivery ni activar acciones por tener solo un nombre.
- Universal links/deep links de dominio y distribución en tiendas siguen
  pendientes; no confundir rutas internas implementadas con asociación verificada.

## Mi negocio: acceso y edición privados

- Más → Mi negocio. Solo propietarios Pro vigentes; vigencia nula sin fin
  programado. Comparar fecha de vigencia con el día de America/Mexico_City según
  contrato, independiente de visibilidad pública del venue.
- Un negocio por instalación y un dispositivo por negocio. Sin cuenta, contraseña
  ni SMS. QR privado generado por admin, un uso, 24 h; nuevo QR cancela el anterior.
  Mostrar nombre/portada antes de confirmar; previsualizar no consume el QR.
- Credenciales seguras: Keychain ThisDeviceOnly en iOS y archivo cifrado con
  Android Keystore fuera de backups. No copiar, registrar ni incrustar tokens.
  Renovar Pro no revive acceso revocado; cambio de teléfono requiere revocación
  y nuevo QR. No borrar vinculación al instalar una actualización.
- Guardar publica cambios explícitos; edición conserva borrador y avisa antes de
  descartar. Respetar revisión/conflictos, recarga, errores y límites de archivos.
  No cambiar endpoints, validadores ni permisos por un ajuste visual.
- Secciones: información, contacto, ubicación, horarios, logo/portada, galería,
  menú/productos, servicios, catálogo PDF, promociones/cupones y novedad del día.
  Filtrar menú/servicios según tipo. Galería máximo 10; novedad vigente 24 h.
  Admin conserva plan, pagos, plaza/zona, destacados, patrocinados y QR/revocación.
- Diseño actual: cabecera de ficha y tarjetas con título/explicación. Textos,
  enlaces, edición y confirmaciones neutros, **sin verde**; botones primarios
  neutros de alto contraste. Errores/destructivas conservan rojo. Aplicar al área
  del propietario, formularios y sheets; no cambiar globalmente el tema público.

## Estado comprobado y pendientes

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
- Últimos builds de iOS dispositivo y Android aprobados e instalados en el iPhone
  y emulador. Pruebas nativas iOS: promociones compactas sin recorte, emprendedores
  con sheet/exclusión de Explorar, Más sin selector/entrada a Mi negocio.
  Capturas y resultados locales ignorados por Git. No repetir ni ampliar la
  evidencia más allá del alcance registrado en ITERATION_LOG.md.
- Pendiente manual: dashboard y formularios de Mi negocio con vinculación real,
  revisión del usuario en iPhone y cobertura visual completa Android. No fabricar
  sesiones privadas ni contenido de producción para validar apariencia.
- Mantener pausados los analíticos, sin activar recolección ni cola al cerrar.
  Distribución App Store/Play Store y reporte por campaña siguen pendientes.

## Reproducir y continuar

- Configuración local y firma no se publican; consultar README para XcodeGen,
  Gradle, fixtures y ambientes. No guardar claves ni tokens en el contexto.
- Ejemplo Android con API publicada: `./gradlew :androidApp:assembleProductionDebug
  -Pvvn.productionApiBaseUrl=https://api.vivevallenorte.com/api/v1` (una línea).
- iOS: `VVN-Production` / `ProductionDebug`, derivación `build-ios-device` ignorada.
  No regenerar identificador/firma por rutina. Compilar dispositivo/simulador
  secuencialmente si ambos regeneran VvnKit y aparecen conflictos SKIE.
- Este cierre crea una rama y publica un commit; no fusiona main, no despliega
  API/admin, no ejecuta migraciones y no cambia datos de usuarios.
