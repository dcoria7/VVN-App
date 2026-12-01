import java.net.URI
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    // Navigation Compose usa rutas tipadas: cada `Route` es @Serializable y sin
    // este plugin no se genera su serializador (falla en tiempo de ejecución, no
    // de compilación — exactamente el tipo de bug que las rutas tipadas evitan
    // en los argumentos pero no en su propio setup).
    alias(libs.plugins.kotlin.serialization)
}

/**
 * El WhatsApp del admin sale de `local.properties` (que no se versiona) para no
 * dejar un número en el repo. Falta leerlo desde `GET /api/v1/config`.
 */
val adminWhatsApp: String = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}.getProperty("vvn.adminWhatsApp", "")

val stagingApiUrl = providers.gradleProperty("vvn.stagingApiBaseUrl")
    .orElse("http://10.0.2.2:3123/api/v1").get()
val productionApiUrl = providers.gradleProperty("vvn.productionApiBaseUrl").orElse("").get()
val useFixtures = providers.gradleProperty("vvn.useFixtures").orElse("false").get().toBooleanStrict()
fun validateApiUrl(raw: String, allowLocal: Boolean) {
    val uri = URI(raw)
    val local = uri.host in listOf("localhost", "127.0.0.1", "10.0.2.2")
    require((uri.scheme == "https" || (allowLocal && local && uri.scheme == "http")) &&
        uri.host != null && uri.userInfo == null && uri.rawPath.trimEnd('/') == "/api/v1" &&
        uri.rawQuery == null && uri.rawFragment == null) {
        "Configura la URL de este ambiente: HTTPS con /api/v1; HTTP local solo en staging debug."
    }
}
val validateStaging = tasks.register("validateStagingApi") { doLast { validateApiUrl(stagingApiUrl, true) } }
val validateStagingRelease = tasks.register("validateStagingReleaseApi") { doLast { validateApiUrl(stagingApiUrl, false) } }
val validateProduction = tasks.register("validateProductionApi") {
    doLast {
        validateApiUrl(productionApiUrl, false)
        require(productionApiUrl.trimEnd('/') != stagingApiUrl.trimEnd('/')) { "Staging y production necesitan URLs diferentes." }
    }
}
tasks.configureEach {
    when (name) {
        "preStagingDebugBuild" -> dependsOn(validateStaging)
        "preStagingReleaseBuild" -> dependsOn(validateStagingRelease)
        "preProductionDebugBuild", "preProductionReleaseBuild" -> dependsOn(validateProduction)
    }
}

android {
    namespace = "com.clicklocal.vvn"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.clicklocal.vvn"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 1
        versionName = "0.1.0"

        buildConfigField("String", "ADMIN_WHATSAPP", "\"$adminWhatsApp\"")
        buildConfigField("String", "VVN_API_BASE_URL", "\"\"")
    }

    flavorDimensions += "environment"
    productFlavors {
        create("staging") {
            dimension = "environment"
            applicationIdSuffix = ".staging"
            versionNameSuffix = "-staging"
            resValue("string", "app_name", "VVN Staging")
            buildConfigField("String", "VVN_ENVIRONMENT", "\"staging\"")
            buildConfigField("String", "VVN_API_BASE_URL", "\"${stagingApiUrl.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
            buildConfigField("boolean", "USE_FIXTURES", useFixtures.toString())
        }
        create("production") {
            dimension = "environment"
            resValue("string", "app_name", "Vive Valle Norte")
            buildConfigField("String", "VVN_ENVIRONMENT", "\"production\"")
            buildConfigField("String", "VVN_API_BASE_URL", "\"${productionApiUrl.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
            buildConfigField("boolean", "USE_FIXTURES", "false")
        }
    }
    buildTypes {
        release {
            buildConfigField("boolean", "USE_FIXTURES", "false")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources.excludes += setOf(
            "/META-INF/{AL2.0,LGPL2.1}",
            "/META-INF/versions/9/previous-compilation-data.bin",
        )
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":shared"))
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    implementation("androidx.exifinterface:exifinterface:1.4.2")

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.browser)
    implementation(libs.kotlinx.serialization.json)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    implementation(libs.maplibre.android)
}
