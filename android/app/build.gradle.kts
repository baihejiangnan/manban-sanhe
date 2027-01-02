import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.File
import java.util.Properties

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.isFile) {
        val cleanText = keystorePropertiesFile.readText(Charsets.UTF_8).removePrefix("\uFEFF")
        cleanText.reader().use(::load)
    }
}

fun signingProp(propKey: String, envKey: String): String =
    System.getenv(envKey)?.takeIf { it.isNotBlank() }
        ?: keystoreProperties.getProperty(propKey)?.trim()?.takeIf { it.isNotBlank() }
        ?: ""

val releaseStorePath = signingProp("storeFile", "PETALO_KEYSTORE_PATH")
val releaseStorePassword = signingProp("storePassword", "PETALO_KEYSTORE_PASSWORD")
val releaseKeyAlias = signingProp("keyAlias", "PETALO_KEY_ALIAS")
val releaseKeyPassword = signingProp("keyPassword", "PETALO_KEY_PASSWORD")
val releaseStoreFile = releaseStorePath.takeIf { it.isNotBlank() }?.let { path ->
    val raw = File(path)
    if (raw.isAbsolute) raw else rootProject.file(path)
}
val hasReleaseKeystore = releaseStoreFile?.isFile == true &&
    releaseStorePassword.isNotBlank() &&
    releaseKeyAlias.isNotBlank() &&
    releaseKeyPassword.isNotBlank()
if (keystorePropertiesFile.isFile && !hasReleaseKeystore) {
    throw GradleException(
        "Found ${keystorePropertiesFile.absolutePath} but release signing config is incomplete or storeFile is missing ($releaseStoreFile).",
    )
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

android {
    namespace = "com.manbansanhe.app"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.manbansanhe.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 15
        versionName = "0.3.3"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        androidResources {
            localeFilters += listOf("zh", "en")
        }
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/androidx/*/LICENSE.txt",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
                "META-INF/*.version",
                "DebugProbesKt.bin",
                "kotlin-tooling-metadata.json",
            )
        }
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            // 优先使用固定专属正式签名（android/keystore.properties 或环境变量），确保跨设备编译与 App 内更新永久可覆盖平替升级
            signingConfig = if (hasReleaseKeystore) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

composeCompiler {
    stabilityConfigurationFiles.add(layout.projectDirectory.file("compose_compiler_config.conf"))
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(libs.core.ktx)
    implementation(libs.activity.compose)
    implementation(libs.fragment)
    implementation(libs.lifecycle.compose)
    implementation(libs.lifecycle.vm)
    implementation(libs.lifecycle.vmktx)
    implementation(libs.navigation.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    debugImplementation(libs.compose.tooling)
    debugImplementation(libs.compose.manifest)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.coil.compose)
    implementation(libs.coil.okhttp)
    implementation(libs.okhttp)
    implementation(libs.jsoup)
    implementation(libs.biometric)
    implementation(libs.serialization.json)
    implementation(libs.coroutines.android)
    implementation(libs.haze)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.android.junit)
    androidTestImplementation(libs.android.runner)
    androidTestImplementation(libs.room.test)
    androidTestImplementation(libs.compose.test)
}

// Work around JDK 18+ Windows CP936 @argfile decoding mismatch when checkout path contains non-ASCII characters.
if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true) &&
    projectDir.absolutePath.any { it.code > 127 }
) {
    tasks.withType<Test>().configureEach {
        doFirst {
            val stageRoot = File(System.getProperty("java.io.tmpdir"), "manban-sanhe-test-cp/$name")
            stageRoot.deleteRecursively()
            stageRoot.mkdirs()
            var idx = 0
            val mapped = classpath.files.map { entry ->
                if (entry.absolutePath.none { it.code > 127 } || !entry.exists()) {
                    entry
                } else {
                    val dest = if (entry.isDirectory) {
                        File(stageRoot, "d${idx++}").also { entry.copyRecursively(it, overwrite = true) }
                    } else {
                        File(stageRoot, "f${idx++}-${entry.name.replace(Regex("[^A-Za-z0-9._-]"), "_")}").also {
                            entry.copyTo(it, overwrite = true)
                        }
                    }
                    dest
                }
            }
            classpath = project.files(mapped)
        }
    }
}
