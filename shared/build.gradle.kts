import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.skie)
}

// Nombre del framework que importa Swift: `import VvnKit`.
val frameworkName = "VvnKit"
val xcf = XCFramework(frameworkName)

// Golden fixtures: `fixtures/rules.json` lo produce el script del repo web
// (scripts/export-rule-fixtures.ts) con pares entrada→salida de cada regla. Se
// incrusta como código generado porque commonTest no tiene forma portable de
// leer un recurso, y se trocea porque un literal de String mayor a 64 KB no
// cabe en el pool de constantes de la JVM.
//
// Los fixtures de DATOS (negocios, fichas) NO se incrustan: pesan medio mega y
// van en los recursos de cada app, leídos por un FixtureReader de plataforma.
val goldenDir = layout.buildDirectory.dir("generated/golden/kotlin")

val generateGoldenFixtures = tasks.register("generateGoldenFixtures") {
    val source = rootProject.layout.projectDirectory.file("fixtures/rules.json").asFile
    // inputs.files (en plural) tolera que el archivo no exista todavía; inputs.file
    // falla en la validación de la tarea. El repo web puede no haber exportado aún.
    inputs.files(source)
        .withPropertyName("rulesJson")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.dir(goldenDir)
    doLast {
        val outFile = goldenDir.get().asFile
            .resolve("com/clicklocal/vvn/rules/GoldenFixtures.kt")
        outFile.parentFile.mkdirs()
        val json = if (source.isFile) source.readText() else ""
        val chunks = json.chunked(20_000)
        outFile.writeText(
            buildString {
                appendLine("// GENERADO por :shared:generateGoldenFixtures. No editar.")
                appendLine("package com.clicklocal.vvn.rules")
                appendLine()
                appendLine("internal object GoldenFixtures {")
                appendLine("    /** false cuando el repo web todavía no ha exportado fixtures/rules.json. */")
                appendLine("    val isAvailable: Boolean = ${json.isNotBlank()}")
                if (chunks.isEmpty()) {
                    appendLine("    val json: String = \"\"")
                } else {
                    chunks.forEachIndexed { index, chunk ->
                        appendLine("    private const val PART_$index: String = \"${escapeKotlin(chunk)}\"")
                    }
                    appendLine(
                        "    val json: String = " +
                            chunks.indices.joinToString(" + ") { "PART_$it" },
                    )
                }
                appendLine("}")
            },
        )
    }
}

fun escapeKotlin(text: String): String = buildString(text.length + 16) {
    for (char in text) {
        when (char) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            '$' -> append("\\$")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> append(char)
        }
    }
}

kotlin {
    jvmToolchain(17)

    // Target de Android con el plugin nuevo de AGP para KMP: el viejo
    // com.android.library ya no es compatible con el plugin multiplatform en el
    // mismo módulo (AGP 9).
    android {
        namespace = "com.clicklocal.vvn.shared"
        compileSdk = libs.versions.compileSdk.get().toInt()
        minSdk = libs.versions.minSdk.get().toInt()
        // Corre commonTest en la JVM del host: es el ciclo rápido de las reglas.
        withHostTest {}
    }

    // Solo arm64: dispositivo real y simulador de Apple Silicon. Para compilar
    // en un Mac Intel, agregar iosX64() aquí (entra solo al XCFramework).
    listOf(
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { target ->
        target.binaries.framework {
            baseName = frameworkName
            // Estático: nada que firmar ni embeber como dylib en la app.
            isStatic = true
            xcf.add(this)
        }
    }

    // kotlin.time.Instant / kotlin.time.Clock siguen marcados como experimentales
    // en esta versión; se acepta explícitamente en todo el módulo en vez de
    // sembrar @OptIn en cada archivo.
    sourceSets.all {
        languageSettings {
            optIn("kotlin.time.ExperimentalTime")
            optIn("kotlinx.serialization.ExperimentalSerializationApi")
        }
    }

    sourceSets {
        commonMain {
            dependencies {
                implementation(libs.kotlinx.coroutines.core)
                implementation(libs.kotlinx.serialization.json)
                api(libs.kotlinx.datetime)
                implementation(libs.ktor.client.core)
                implementation(libs.ktor.client.content.negotiation)
                implementation(libs.ktor.serialization.json)
                implementation(libs.ktor.client.logging)
            }
        }
        commonTest {
            kotlin.srcDir(generateGoldenFixtures.map { goldenDir })
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.turbine)
            }
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
    }
}

skie {
    build {
        // Framework estático que no se distribuye como binario: no hace falta
        // library evolution, y apagarlo acelera el link.
        enableSwiftLibraryEvolution.set(false)
    }
    analytics {
        disableUpload.set(true)
    }
}

// La integración real no debe reutilizar resultados de otro entorno/manifiesto.
tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    val fixtures = providers.environmentVariable("VVN_STAGING_FIXTURES")
    inputs.property("vvnStagingFixtures", fixtures.orElse(""))
    if (fixtures.isPresent) {
        environment("VVN_STAGING_FIXTURES", fixtures.get())
        outputs.upToDateWhen { false }
        outputs.cacheIf { false }
    }
}
