import org.jetbrains.kotlin.gradle.dsl.JvmTarget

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
        versionCode = 3
        versionName = "0.2.1-merged"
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

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            // 使用 debug keystore 签名，确保真机 adb install -r 可无缝覆盖升级并保留现有账号/收藏/进度数据
            signingConfig = signingConfigs.getByName("debug")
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
