# Pasaporte VVN

Diseño e implementación local del piloto para iOS y Android · 2 de diciembre de 2026.

## Corrección vigente tras inspeccionar la base

El error 42723 permitió comprobar en la base compartida ClickLocal que ya
existen seis tablas privadas del Pasaporte y las funciones `vvn_passport_admin`
y `vvn_passport_api`. La ausencia de su fuente en la rama local no significaba
ausencia de implementación en base. La revisión remota fue de solo lectura.
No se encontraron las dos tablas públicas de la migración nueva fallida.

Se retiró `20261203040552_vvn_passport_admin.sql` de la cadena ejecutable y se
archivó como texto. **No ejecutar ni reemplazar la función existente.** El admin
ahora usa su contrato `p_brand,p_op,p_args`, operaciones `list` y `save`,
`participants` y versiones MD5. Guardar publica según fechas; el contrato no
admite borradores ni pausa. Antes de iniciar se edita la ruta; una vez iniciada,
solo nombre y ampliación de vigencia. Pasaron 40 pruebas, tipos/lint, revisión
visual con acciones simuladas y compilación en modo `compile`.

`vvn-pruebas` no tenía la función admin. Recuperar y reconciliar las fuentes de
API y migraciones antes de reconstruir ese entorno. La existencia de funciones
en base no comprueba el despliegue HTTP. El contrato actualizado está en
`../ClickLocalWebApp/docs/pasaporte-admin.md` desde la raíz de apps. Los apartados
de implementación administrativa y migración que siguen quedan superados por
esta corrección; las comprobaciones SQL del esquema retirado no validan el instalado.

Revisión del 2 de diciembre: las ramas consultadas de VVN-API no contienen
`POST /api/v1/pasaporte` ni la migración base que se mencionaba previamente.
Las apps tienen implementado el cliente del contrato previsto; esto no acredita
un servicio operativo. La recuperación de progreso al cambiar de teléfono
queda pendiente.

Se implementó ahora el panel `/admin/pasaporte` en ClickLocalWebApp: borradores
del pasaporte general, participantes VVN gratuitos o Pro, compra elegible, meta,
premio, responsable de canje y fechas inclusivas de México. Publicación explícita,
pausa/reanudación, una ruta general activa/programada por marca y reglas fijas
tras publicar. Requiere aplicar `20261203040552_vvn_passport_admin.sql` y desplegar
el admin; no se aplicaron cambios remotos. Esta migración configura rutas, no
compras, sellos ni sesiones. Los permisos de caja quedan definidos por los
participantes y el responsable del premio; emitir accesos limitados y operar
el QR sigue pendiente de VVN-API. Contrato y evidencia vigentes en
`../ClickLocalWebApp/docs/pasaporte-admin.md` desde la raíz de apps.

## Presentación nativa integrada el 6 de diciembre

El diseño de libreta elegido en los bocetos se incorporó al código SwiftUI y
Compose: páginas cálidas en claro y grafito en oscuro, cubierta verde y capas
de papel. Ajuste posterior a captura del usuario: sin costura ni rayas laterales;
esquinas más contenidas, borde fino, grano sutil y cubierta separada del papel. La cabecera impresa dice solo PASAPORTE. Descubre usa una tarjeta del
mismo estilo, sin franja con VVN repetido. Composición vigente de Descubre, según
la referencia del usuario: cabecera arriba; nombre, premio y progreso a la
izquierda; sellos pequeños en la mitad derecha con scroll horizontal solo allí;
Ver pasaporte alineado abajo a la derecha. Debajo, acceso Pasaportes de negocios
como tira compacta del mismo papel beige y textura del pasaporte, sin cubierta verde ni línea fina interior,
solo título en negrita y chevrón, sin icono ni subtítulo. El usuario descartó
la fila verde con icono porque no seguía el diseño. Toda la fila abre
la lista existente; sustituye el enlace simple que pasaba desapercibido.
Compilaciones iOS/Android aprobadas, revisión del componente SwiftUI con muestras
en claro/oscuro completada y actualización instalada en iPhone 16 sin desinstalar.
El usuario aprobó la tira de papel anterior y después pidió quitar de ese botón
la cubierta verde y la línea interior. El ajuste solo beige se comprobó en
previsualización nativa clara; compilaciones iOS/Android aprobadas. Validación
del usuario de ese último ajuste y visual Android pendientes. No centrar el contenido en una pila
vertical. No hay número decorativo de página.

El detalle explica comprar en la cantidad de negocios distintos indicada por la
meta y muestra la condición recibida de API bajo Compra elegible en cada negocio.
No interpretar el texto libre «de todo» como una condición nueva ni modificarlo.
Sellos pequeños con nombre del negocio dentro, sin números ni botón Pendiente.
En detalle se distribuyen siempre en tres columnas, incluso si solo hay uno o
dos negocios, y agregan filas hacia abajo sin scroll horizontal. Con tamaño de letra
de accesibilidad se usa una columna para conservar
legibilidad. Un sello conseguido añade marca de verificación y color; los sellos
del detalle siguen abriendo la ficha. Premio, lugar de canje, fecha legible y QR permanecen.
En oscuro los textos son neutros y el verde queda para avance, sellos conseguidos
y acción principal. No modifica las operaciones de compra, canje ni credenciales.

En Descubre los sellos van en una sola fila de scroll horizontal, de 68 pt/dp
en tamaño de texto normal, dentro de la columna derecha. Solo esa franja se desplaza: el resto de la tarjeta
conserva su altura, independientemente de la cantidad de negocios. El tamaño
crece con texto de accesibilidad. Ver pasaporte es una acción independiente,
fuera del scroll, para evitar aperturas accidentales al deslizar los sellos. Nombre, premio y progreso alineados a la izquierda; acción abajo a la derecha. El indicador de carga del detalle se centra con su etiqueta. Títulos
de instrucciones, sellos y premio más grandes y en negrita. El premio no lleva
icono en ninguna de las dos vistas. La cápsula usa el verde oficial fijo #1A7A1A
con texto blanco en claro y oscuro; la cubierta usa los verdes de marca.

Compilaciones nativas de iOS ProductionDebug para dispositivo y Android
ProductionDebug aprobadas. Firma iOS verificada y actualización instalada sobre
VVN existente en el iPhone 16, sin desinstalar. Tras el refinamiento se revisaron
los componentes SwiftUI extraídos del código real en una app temporal aislada,
con datos de muestra: tarjeta clara con sellos, detalle oscuro con títulos
reforzados y premio sin icono, y carga centrada en simulador iPhone 16.
La versión compacta se comprobó con cinco negocios de muestra: franja de
Descubre de una fila con contenido que desborda horizontalmente y detalle con
tres sellos en la primera fila y dos en la segunda. Compilaciones iOS/Android
aprobadas. La composición lateral posterior se comparó con la referencia del
usuario en captura nativa clara: resumen izquierdo, sellos derechos y enlace
inferior derecho; versión final instalada en el iPhone 16 sin desinstalar.
Verificados ausencia de rayas, nombres dentro de sellos también en Descubre,
textos centrados, encabezado Tus sellos sin salto forzado y fecha compacta; corregida
la sombra para que afecte a la libreta y no a los textos. La captura PNG falló
por espacio; la comprobación se completó con JPEG, sin borrar artefactos ajenos.
La previsualización no valida API, QR ni instalación Android. Revisión visual del
usuario en el iPhone y visual de Android pendientes.

## Validación local

La lista siguiente conserva evidencia anotada antes de esta revisión. Los
resultados de API no se reconfirmaron y no corresponden a una implementación
de Pasaporte presente en las ramas revisadas. Para el admin nuevo pasaron
29 pruebas, 23 comprobaciones PostgreSQL aisladas, tipos/lint, revisión visual
móvil/escritorio con acciones simuladas y compilación Next.js en modo `compile`.
El build normal requiere datos para prerenderizar otras páginas públicas.

- iOS StagingDebug compiló para dispositivo genérico sin firma. Android
  StagingDebug generó un APK. En el núcleo compartido pasaron 188 pruebas
  y se omitió una integración opcional.
- VVN-API pasó la revisión de tipos y 204 pruebas. En una base aislada se
  comprobó el alta del dispositivo, una compra que suma a ambos retos, el
  reintento de compra, los permisos del acceso gratuito y el canje único.
- Queda pendiente aplicar los cambios de API y su migración en staging,
  seleccionar los negocios y premios del piloto y probar el QR entre teléfonos.

El Pasaporte general de Descubre premia compras en varios negocios aprobados
del directorio. Los negocios Pro pueden ofrecer un reto propio para premiar
compras repetidas. Una compra elegible puede avanzar en los dos retos con
una confirmación en caja. El check-in se retoma al terminar este proyecto.

## Pantallas del vecino

| Pantalla | Orden visual de arriba a abajo | Acciones |
|---|---|---|
| **Descubre** | Hasta 3 rutas generales vigentes. La primera (premio listo o mayor avance) en grande, con nombre, premio, progreso «1 de 3 negocios» y sellos. Las demás en filas con nombre, premio y un círculo por sello; con más de 5 sellos, el texto «1 de 6 negocios». Las canjeadas dicen «Canjeado» y van al final. | **Ver pasaporte**, tocar una fila para abrir su pasaporte completo y fila destacada **Pasaportes de negocios**. |
| **Pasaporte general** | Libreta con nombre, progreso, instrucciones, compra elegible, sellos de negocios, premio y fecha límite. | Cada sello abre la ficha. Acción inferior **Mostrar mi QR**. Al completar el reto aparece **Canjear beneficio**. |
| **Pasaportes de negocios** | Lista de retos Pro activos. Primero los que tienen premio disponible o progreso. Cada tarjeta muestra negocio, premio y avance. | Abrir un reto. También se puede entrar al detalle desde la ficha del negocio correspondiente. |
| **Reto de un negocio** | Nombre del local, premio, sellos «2 de 4 compras», compra elegible, vigencia y lugar de canje. | **Mostrar mi QR** o **Canjear beneficio** según estado. |
| **Mostrar mi QR / Canjear beneficio** | Pantalla con título según la operación, QR centrado, caducidad y una instrucción breve para caja. En el canje, mostrar también premio y comercio autorizado. | **Cerrar**. Si caduca, **Generar otro código**. Si se confirma una compra, mostrar cada sello otorgado y su nuevo progreso. |

Ejemplo de contenido para visualizar la ruta: **Ruta del café · 1 de 3
negocios · Completa la ruta y recibe una bebida de cortesía**. Ejemplo de
regla del piloto: «Compra una bebida participante en tres cafeterías
distintas». Los negocios, el premio y las fechas se acuerdan antes de publicar.

La tarjeta y el detalle usan la libreta descrita arriba, adaptada a claro y
oscuro. Los sellos incluyen nombre y estado accesibles.
La cámara y el QR tienen cierre explícito. Los detalles navegan en la pila
nativa y conservan la posición de Descubre al volver. Usar SwiftUI y Compose,
respetar texto ampliado y áreas de toque mínimas de 44 pt en iOS y 48 dp en
Android. Verificar VoiceOver y TalkBack en el flujo de caja.

## Qué ve el comercio en caja

En **Más → Mi negocio → Pasaporte VVN** aparecen **Validar compra**,
**Validar canje** e **Historial**. Los comercios gratuitos autorizados
pueden operar el pasaporte general. Los Pro pueden configurar su reto.

| Paso | Vecino | Comercio |
|---|---|---|
| **Compra** | Paga de la forma habitual y muestra su QR. | Abre **Validar compra**, escanea y revisa el resumen. La pantalla muestra las condiciones y los sellos que podrían sumar. |
| **Confirmación** | Espera con el QR abierto y ve el resultado cuando la app recibe la confirmación. | Comprueba el cobro y que los productos cumplan las reglas. Marca las condiciones que sí se cumplieron cuando los retos tienen requisitos distintos. Toca **Confirmar compra**. |
| **Canje** | Abre el beneficio ganado y muestra su QR de canje. | Abre **Validar canje**, escanea, revisa el premio y toca **Confirmar canje** al entregarlo. |

Ejemplo de confirmación: «Ruta del café · sello nuevo» y «Café del barrio ·
3 de 4 compras». Si el vecino ya tiene el sello general en ese negocio,
la vista lo indica y permite otorgar el del reto Pro cuando corresponde.
Si la compra no suma a ningún reto, se informa antes de confirmar.

### Estados y recuperación

| Situación | Comportamiento |
|---|---|
| QR vencido o de otra operación | Explicar el motivo y permitir volver a escanear. El vecino puede generar un código nuevo. |
| Comercio sin permiso o fuera de la ruta | Bloquear la confirmación y mostrar el motivo. Para canjes, indicar el negocio autorizado al vecino. |
| Cámara sin permiso | Explicar para qué se usa y ofrecer abrir Ajustes. |
| Sin conexión o respuesta incierta | Conservar el último progreso confirmado. Si el comercio ya confirmó, consultar el resultado de la misma operación al recuperar conexión y permitir reintentar con el mismo identificador. |
| Beneficio canjeado o vencido | Mostrar el estado y la fecha, y retirar la acción de generar QR. |

## Reglas para implementar la validación

- VVN-API emite un código temporal y opaco por operación. Verifica su vigencia,
  tipo y uso junto con la sesión del comercio y el alcance del dispositivo
  vinculado. El QR de compra, el de canje y el de vinculación tienen propósitos
  distintos. El escaneo solo consulta qué se puede confirmar.
- La confirmación de compra consume el código, registra la compra y aplica los
  sellos y beneficios correspondientes en una sola transacción. La API vuelve
  a verificar permisos, vigencia y progreso antes de escribir. Un reintento
  autenticado de una operación registrada devuelve su resultado, aunque el
  código ya haya vencido.
- El sello general es único por vecino, reto y negocio. El sello Pro es único
  por vecino, reto y operación de compra. El piloto confía en que caja emita
  una confirmación por cobro. Un código de compra nuevo no acredita por sí
  mismo un cobro nuevo.
- El canje se confirma una sola vez por beneficio. El historial del comercio
  muestra fecha, resultado y avance otorgado en su propio local. Importe,
  medio de pago y datos de tarjeta quedan fuera del piloto.
- Para el piloto se propone abrir el Pasaporte sin registro y vincular el
  progreso a una credencial de la app validada por la API y guardada de forma
  segura. La recuperación del progreso al cambiar de teléfono es una decisión
  pendiente. El vecino debe conocer ese alcance antes de empezar el piloto.

## Orden de entrega y criterios del piloto

1. Diseñar en ambas plataformas la tarjeta de Descubre, el detalle general,
   los retos Pro y el recorrido de caja, con estados de progreso, premio y error.
2. Acordar la credencial del vecino, los permisos limitados del comercio y
   la operación transaccional de compra y canje en VVN-API. El admin de VVN
   prepara la ruta general y autoriza a sus participantes.
3. Implementar el recorrido completo con una ruta de tres negocios y un
   reto Pro. Fijar las condiciones de compra y el responsable del premio
   antes de activar cada reto.
4. Probar por separado en iPhone y Android el escaneo entre dos dispositivos,
   la compra que suma a ambos, la pérdida de conexión durante la confirmación,
   el reintento, el comercio gratuito con permisos limitados y el canje único.
5. Medir con los registros operativos del piloto cuántos vecinos con un primer
   sello obtienen un segundo y cuántos completan y canjean el reto.
