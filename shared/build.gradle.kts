import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.skie)
}

// Framework name used by Swift: `import VvnKit`.
val frameworkName = "VvnKit"
val xcf = XCFramework(frameworkName)

// The web repository's scripts/export-rule-fixtures.ts exports input/output pairs to
// `fixtures/rules.json`. Embed them as generated code because commonTest has no portable
// resource reader. Split them so each String literal fits the JVM's 64 KB constant pool
// limit.
//
// Data fixtures for venues and details are about half a megabyte. Package them as app
// resources for a platform FixtureReader.
val goldenDir = layout.buildDirectory.dir("generated/golden/kotlin")

val generateGoldenFixtures = tasks.register("generateGoldenFixtures") {
    val source = rootProject.layout.projectDirectory.file("fixtures/rules.json").asFile
    // Use inputs.files, which tolerates a missing file. inputs.file fails task validation
    // before the web repository has exported it.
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

    // Use the new AGP Android plugin for KMP. AGP 9 no longer supports applying
    // com.android.library and the multiplatform plugin in the same module.
    android {
        namespace = "com.clicklocal.vvn.shared"
        compileSdk = libs.versions.compileSdk.get().toInt()
        minSdk = libs.versions.minSdk.get().toInt()
        // Run commonTest on the host JVM for fast feedback on shared rules.
        withHostTest {}
    }

    // Build arm64 for physical devices and Apple Silicon simulators. Add iosX64() here for
    // Intel Macs and it will join the XCFramework.
    listOf(
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { target ->
        target.binaries.framework {
            baseName = frameworkName
            // Use a static framework so the app has no dylib to embed or sign.
            isStatic = true
            xcf.add(this)
        }
    }

    // This version still marks kotlin.time.Instant and kotlin.time.Clock experimental. Opt
    // in at module level instead of adding @OptIn to each file.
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
        // The static framework is not externally distributed as a binary. Disable library
        // evolution to speed up linking.
        enableSwiftLibraryEvolution.set(false)
    }
    analytics {
        disableUpload.set(true)
    }
}

// Live integration must not reuse results from a different environment or manifest.
tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    val fixtures = providers.environmentVariable("VVN_STAGING_FIXTURES")
    inputs.property("vvnStagingFixtures", fixtures.orElse(""))
    if (fixtures.isPresent) {
        environment("VVN_STAGING_FIXTURES", fixtures.get())
        outputs.upToDateWhen { false }
        outputs.cacheIf { false }
    }
}
