# Enlaces de VVN — evidencia del 6 de diciembre de 2026

Actualización local del 30 de diciembre: Android cambia su `applicationId` a
`com.dc.vvn` (`com.dc.vvn.staging` en staging). La evidencia de compilación,
firma y asociación web del 6 de diciembre corresponde al paquete anterior
`com.clicklocal.vvn` y no verifica el nuevo. [Web PR #157](https://github.com/dcoria7/ClickLocal-Webapp/pull/157)
agrega `com.dc.vvn` con la misma huella debug local verificada, conserva el
paquete anterior y actualiza la prueba. Pendiente fusionar y desplegar, verificar
el JSON público y probar el enlace real en Android. Al distribuir por Google
Play, agregar también la huella de Play App Signing.

## Alcance y publicación

El usuario autorizó publicar la asociación web, actualizar iOS y añadir Android.
Los enlaces nuevos usan `https://www.vivevallenorte.com/venue/{slug-o-uuid}`.
El núcleo acepta www y apex exactos, HTTPS/443, sin credenciales y con rutas
seguras; conserva parámetros y contexto local. No modifica API, DNS, datos ni
el consentimiento de push. Posteriormente el usuario autorizó vistas de ficha
iguales desde tap o enlace, sin evento por link. Los demás analíticos generales
siguen pausados; ver PRODUCT_RULES.md.

- iOS web: PR [126](https://github.com/dcoria7/ClickLocal-Webapp/pull/126)
  fusionado en `cf62b403f0eec9244834ddc19026d95f01c39034`; Vercel preview y
  producción aprobados. AASA público www HTTP 200 JSON sin Location y CDN de
  Apple HTTP 200 con `MK862QSPK4.com.dc.vvn`, limitado a `/venue/*`.
- iOS nativo: ProductionDebug compiló para dispositivo; firma estricta válida,
  entitlements firmados www/apex y bundle `com.dc.vvn`. Instalación sobre VVN existente
  completada en iPhone DC16 tras reintentar la conexión, sin desinstalar.
  App lanzada correctamente; el usuario confirmó que el enlace compartido abre
  después de actualizar. No se probaron todos los escenarios de abajo.
- Android: el usuario probará una **APK instalada directamente**. ProductionDebug
  compilada y firma comprobada con apksigner; paquete `com.clicklocal.vvn`.
  Certificado SHA-256 real:
  `16:D9:79:48:A0:B7:18:34:F5:3C:D1:92:2C:11:8D:4F:56:15:65:D4:BA:98:93:46:8F:17:B2:A7:1E:DA:25:01`.
  Es la firma debug local de esta APK, no Play App Signing. Release no tiene
  firma configurada; para Play habrá que añadir la huella distribuida por Play.
- Android web: PR [127](https://github.com/dcoria7/ClickLocal-Webapp/pull/127)
  fusionado en `47219b810f7b8040359a1168940e033c7a5f3df3`. Vercel preview y
  producción aprobados. Assetlinks público www HTTP 200 JSON sin Location, con
  paquete y firma idénticos a la APK comprobada. No hay Android conectado para
  instalar; queda pendiente la verificación del sistema y apertura en teléfono.

## Compatibilidad y límites

Vercel Domains mantiene apex → www (308), www/Production y clicklocal-app.com/
Production. Las páginas web siguen con esa canónica. El apex redirige también
los archivos de asociación, por lo que los enlaces antiguos sin www pueden
seguir abriendo el navegador. Una futura excepción debe servir la asociación
apex sin redirect antes de considerarlo verificado.

Android declara **solo www** en el filtro autoVerify, limitado a `/venue/`.
En Android 11 o anterior un solo host sin verificar puede impedir la asociación
de todos; no declarar apex mientras su asociación redirija. El parser compartido
sí conserva compatibilidad con ambos hosts. iOS conserva ambos entitlements.

## Validación realizada y pendiente

Pasaron 18 pruebas web AASA/assetlinks/proxy, TypeScript sin emisión, ESLint de
las rutas nuevas, 13 pruebas seleccionadas KMP de enlaces, y compilación Android.
AASA público y CDN de Apple responden correctamente. Assetlinks público
www también verificado HTTP 200, JSON sin redirect y certificado correcto. La APK compilada contiene
www, `/venue/`, autoVerify y el paquete/certificado documentados.

El usuario confirmó apertura del enlace compartido en iPhone; Android sigue
pendiente de prueba física. Compilar y recibir
JSON correcto no demuestra el salto entre apps. El enlace real comprobado da
HTTP 200 y título de Dany Pizza:
`https://www.vivevallenorte.com/venue/dany-pizza`.
Probar desde Notas/Mensajes, app abierta/cerrada, UTM, enlace inexistente y sin
conexión; la barra de Safari y enlaces del mismo dominio no son concluyentes.
Instalar sobre la app existente, conservando progreso y acceso de propietario.

En Android 12 o posterior, después de instalar la APK y con internet:

```sh
adb shell pm verify-app-links --re-verify com.dc.vvn
adb shell pm get-app-links com.dc.vvn
```

APK local: `androidApp/build/outputs/apk/production/debug/androidApp-production-debug.apk`.
No distribuir el keystore ni publicar huellas inventadas.

Referencias oficiales:
- https://developer.apple.com/documentation/xcode/supporting-associated-domains
- https://developer.apple.com/documentation/technotes/tn3155-debugging-universal-links
- https://developer.android.com/training/app-links/verify-applinks
- https://vercel.com/docs/domains/working-with-domains/deploying-and-redirecting
