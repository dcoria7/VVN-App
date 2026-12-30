import java.net.URI
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    id("com.google.gms.google-services") version "4.6.0"
    alias(libs.plugins.kotlin.compose)
    // Navigation Compose uses typed routes. Each `Route` is @Serializable and needs this
    // plugin to generate its serializer. Omitting it causes a runtime failure.
    alias(libs.plugins.kotlin.serialization)
}

/**
 * Read the admin WhatsApp number from the untracked `local.properties`. Reading it from
 * `GET /api/v1/config` is still pending.
 */
val adminWhatsApp: String = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}.getProperty("vvn.adminWhatsApp", "")

googleServices {
    missingGoogleServicesStrategy = enumValueOf("WARN")
}

val productionFirebaseConfig = layout.projectDirectory.file("src/production/google-services.json")
val validateProductionFirebase = tasks.register("validateProductionFirebase") {
    doLast {
        check(productionFirebaseConfig.asFile.isFile) {
            "Agrega androidApp/src/production/google-services.json para la app Firebase com.dc.vvn antes de compilar Android producción (APK o AAB)."
        }
    }
}
tasks.matching { it.name == "preProductionDebugBuild" || it.name == "preProductionReleaseBuild" }.configureEach {
    dependsOn(validateProductionFirebase)
}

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
        applicationId = "com.dc.vvn"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0.0"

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
    implementation(platform("com.google.firebase:firebase-bom:35.2.0"))
    implementation("com.google.firebase:firebase-messaging")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:${libs.versions.coroutines.get()}")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    implementation("androidx.camera:camera-camera2:1.6.2")
    implementation("androidx.camera:camera-lifecycle:1.6.2")
    implementation("androidx.camera:camera-view:1.6.2")
    implementation("androidx.camera:camera-mlkit-vision:1.6.2")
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
