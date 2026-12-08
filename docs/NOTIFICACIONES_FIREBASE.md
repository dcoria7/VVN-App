# Notificaciones de VVN para la primera versión

Los vecinos activan avisos y ofertas voluntariamente en **Más → Notificaciones**.
El ajuste del teléfono también controla la entrega. El admin, con la sesión
existente, prepara y confirma el envío en **Admin → Notificaciones VVN**.
VVN-API administra suscripciones, público, envíos e historial. Firebase Cloud
Messaging (FCM) entrega en Android y a través de APNs en iOS.

El envío es inmediato y admite hasta 500 instalaciones activas por campaña.
El admin elige iOS, Android o ambos. Son elegibles las instalaciones suscritas
que sincronizaron en los últimos 30 días. El historial distingue lo aceptado por
Firebase de fallos y resultados inciertos. La aceptación no confirma que el
teléfono lo mostró. Tocar un aviso abre VVN. Los analíticos generales se reactivaron el 7 de
diciembre de 2026; las aperturas de push conservan consentimiento y cola
separados ([detalle](PUSH_OPEN_ANALYTICS.md)).

## 1. Crear los proyectos de Firebase

En [Firebase Console](https://console.firebase.google.com/) crea un proyecto para
**staging** y otro para **producción**, con Google Analytics desactivado.
Registra una app iOS y una Android en cada proyecto. Usa el ID exacto de cada app
y guarda los archivos descargados en estas rutas dentro de VVN app.

| Ambiente | Plataforma | Identificador | Archivo y destino |
| --- | --- | --- | --- |
| Staging | iOS | `com.clicklocal.vvn.staging` | `GoogleService-Info.plist` → `iosApp/Config/Firebase/staging.plist` |
| Producción | iOS | `com.dc.vvn` | `GoogleService-Info.plist` → `iosApp/Config/Firebase/production.plist` |
| Staging | Android | `com.clicklocal.vvn.staging` | `androidApp/src/staging/google-services.json` |
| Producción | Android | `com.clicklocal.vvn` | `androidApp/src/production/google-services.json` |

El script de iOS copia el plist del ambiente al bundle. Gradle procesa el JSON
del flavor. Los archivos de configuración se colocan en la máquina que compila.
El archive y el AAB de producción requieren sus archivos correspondientes.

[Configuración iOS en Firebase](https://firebase.google.com/docs/cloud-messaging/ios/get-started) · [Configuración Android en Firebase](https://firebase.google.com/docs/cloud-messaging/android/get-started)

## 2. Habilitar APNs para iOS

1. En [Apple Developer](https://developer.apple.com/account/resources/identifiers/list), abre cada App ID explícito y habilita **Push Notifications**. Regenera los perfiles o deja que Xcode los actualice con firma automática. Conserva tu Team y el bundle ID actual.
2. En **Certificates, Identifiers & Profiles → Keys**, crea o selecciona una clave con **Apple Push Notifications service (APNs)** habilitado. Conserva el archivo `.p8`, **Key ID** y **Team ID**. Si la clave está limitada a un tema o ambiente, elige una que cubra el bundle y ambiente del build que probarás.
3. En cada proyecto de Firebase entra a **Project settings → Cloud Messaging → Apple app configuration**. Sube la clave APNs en el ambiente que corresponda e introduce el Key ID y el Team ID. Para probar TestFlight y App Store, la configuración debe cubrir **APNs de producción**.
4. En VVN app ejecuta `cd iosApp && xcodegen generate`. Abre `VVN.xcodeproj`, selecciona el Team y confirma **Push Notifications** en Signing & Capabilities. El proyecto declara el entitlement `aps-environment`. Verifica `development` en el dispositivo con Debug y `production` en el archive de distribución firmado.

[Subir la clave APNs](https://firebase.google.com/docs/cloud-messaging/ios/get-started#upload_your_apns_authentication_key)

## 3. Configurar VVN-API y el admin

1. El código de admin y API ya está integrado localmente (5 de diciembre). Para
   reproducirlo en otro checkout, el ZIP de implementación contiene un
   parche para VVN-API y otro para ClickLocalWebApp. Desde la raíz de cada
   repositorio, comprueba `git apply --check /ruta/al/parche.patch` y luego aplica
   `git apply /ruta/al/parche.patch`.
2. En Google Cloud Console comprueba que **Firebase Cloud Messaging API (HTTP v1)**
   esté habilitada en cada proyecto. En **IAM y administración → Cuentas de
   servicio**, crea una cuenta por ambiente con el rol **Firebase Cloud Messaging
   API Admin** (`roles/firebasecloudmessaging.admin`), o un rol personalizado con
   `cloudmessaging.messages.create` donde tu organización permita ese rol.
   Genera una clave JSON para esa cuenta y almacénala como secreto de Vercel
   **solo en VVN-API**. El secreto del admin puede generarse localmente con
   `openssl rand -hex 32`. Usa un valor distinto por ambiente.
3. Configura estas variables en los despliegues correspondientes.

   | Proyecto | Variable | Valor |
   | --- | --- | --- |
   | VVN-API | `VVN_FIREBASE_PROJECT_ID` | ID del proyecto Firebase de ese ambiente |
   | VVN-API | `VVN_FIREBASE_SERVICE_ACCOUNT_JSON` | Contenido completo del JSON de la cuenta de servicio |
   | VVN-API y admin | `VVN_PUSH_ADMIN_SECRET` | Mismo secreto en API y admin de ese ambiente |
   | Admin | `VVN_PUSH_API_URL` | URL de VVN-API con `/api/v1` al final |
   | Admin | `VVN_PUSH_API_ENVIRONMENT` | `staging` o `production`, el mismo ambiente que la API |

4. Aplica `20261204190000_vvn_push.sql` a la base del ambiente. La migración agrega
   tablas de dispositivos y campañas con RLS de marca. Hazlo primero en
   `vvn-pruebas`. Despliega primero VVN-API y después ClickLocalWebApp.
5. Abre `/admin/notificaciones` con la sesión de administrador. Comprueba el
   ambiente visible y la lista de suscripciones. Esta pantalla es el punto de
   envío operativo. Los archivos `.p8`, la clave JSON de servidor y el secreto del
   admin deben quedar fuera de los repositorios y de los bundles móviles.

[Autorización de FCM HTTP v1](https://firebase.google.com/docs/cloud-messaging/send/v1-api#authorize_http_v1_send_requests) · [Roles de FCM en IAM](https://cloud.google.com/iam/docs/roles-permissions/firebasecloudmessaging)

## 4. Validar antes de enviar a Apple y Google

1. En staging instala en un iPhone físico y en un Android con Google Play
   Services. En iOS usa el esquema **VVN-Staging** y en Android el flavor
   **stagingDebug**. Al abrir por primera vez no debe aparecer un diálogo.
2. En **Más → Notificaciones → Activar**, acepta el permiso del sistema. Desde
   el admin de pruebas confirma que haya una instalación por plataforma. Envía
   un mensaje a iOS, otro a Android y comprueba recepción en primer plano,
   segundo plano y con la app cerrada. Comprueba que tocar el aviso abre VVN.
3. Deniega o revoca el permiso desde Ajustes, prueba la desactivación en Más y
   comprueba que el admin reduzca el público tras la sincronización. Repite con
   una baja sin conexión y vuelve a abrir la app al reconectar. Confirma que un
   reintento del mismo envío en el admin conserva el resultado de la campaña.
4. Repite en el ambiente de producción con una build firmada de **TestFlight**
   y otra de la **prueba interna de Google Play**, antes de habilitar el envío a
   revisión. Usa una audiencia controlada para la primera prueba de producción.
5. En App Store Connect, conserva las notas del QR de **Mi negocio** y añade
   la ruta **Más → Notificaciones** como función opcional. Revisa App Privacy y
   Google Play Data Safety con los datos realmente usados por el build final,
   incluido el identificador de instalación y el token de entrega. Publica el
   aviso de privacidad actualizado con el admin antes de enviar.

[Reglas de App Review](https://developer.apple.com/app-store/review/guidelines/#apple-sites-and-services) · [Permiso en Android](https://developer.android.com/develop/ui/views/notifications/notification-permission) · [Privacidad de los SDK de Firebase](https://firebase.google.com/support/privacy)

## Estado de implementación

Código móvil en el checkout de VVN app; el usuario confirmó la configuración de
Firebase, apps y certificados. API y admin integrados localmente el 5 de diciembre.
La migración canónica está en VVN-API y se entrega una copia en
`artifacts/notificaciones/entrega/20261204190000_vvn_push.sql`; aplicarla una sola
vez por base, no como dos migraciones diferentes.

Pendientes: aplicar/verificar la migración en cada ambiente, comprobar variables
de envío de servidor y enlace admin–API, desplegar primero API y luego admin, y
validar entrega en cada plataforma con audiencia controlada. Pruebas locales de
API, panel simulado y SQL no certifican recepción real ni despliegue.
Guía operativa: `../ClickLocalWebApp/docs/notificaciones-admin.md`.


## Ampliación: medir primeras aperturas (6 de diciembre)

La prueba anterior del usuario en TestFlight confirmó recepción abierta/segundo
plano/cerrada y apertura de VVN. La nueva medición requiere **otra build** y una
campaña nueva con comprobante, además de la migración adicional
`20261206065356_push_open_analytics.sql`. No repetir la migración base ya usada
para el transporte push si está aplicada en ese ambiente.

Al activar notificaciones se puede elegir Activar notificaciones y medir aperturas
o Solo recibir notificaciones; ambas requieren permiso del sistema. Cancelar no
cambia preferencias. El ajuste Medir aperturas de notificaciones permanece en
Más → Privacidad y datos. Está apagado hasta aceptar y no afecta recibir push. Tocar un aviso nuevo registra
una primera apertura por campaña/instalación, con referencia seudónima, plataforma,
fecha y versión app. El admin muestra conteos y detalle; no identifica personas ni
recoge modelo/sistema. Los analíticos generales se reactivaron el 7 de diciembre
de 2026; esta autorización no cambia el consentimiento separado de aperturas.

Publicar el aviso de privacidad y revisar App Privacy/Data Safety con el build
final antes de distribuir la ampliación. Contrato, límites, consentimiento y
pruebas pendientes en [PUSH_OPEN_ANALYTICS.md](PUSH_OPEN_ANALYTICS.md).
