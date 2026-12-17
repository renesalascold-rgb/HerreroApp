plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("app.cash.paparazzi")
}

android {
    namespace = "com.rene.herrero"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.rene.herrero"
        minSdk = 26
        targetSdk = 34
        // Cada compilación de GitHub Actions es una versión nueva (1.0.N)
        val run = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionCode = run
        versionName = "1.0.$run"
        // Solo celulares ARM (todos los Android modernos): el motor 3D pesa menos así
        // (-Pemulador agrega el de los teléfonos simulados, solo para las pruebas)
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") + if (project.hasProperty("emulador")) listOf("x86_64") else emptyList() }
    }

    // Llave fija para que cada versión se instale encima de la anterior.
    // La llave NO está en el repositorio: GitHub Actions la toma de los secretos
    // HERRERO_KEYSTORE_B64 y HERRERO_KEYSTORE_PASSWORD.
    val ksPath = System.getenv("HERRERO_KEYSTORE")
    val ksPass = System.getenv("HERRERO_KEYSTORE_PASSWORD")
    val hasKey = ksPath != null && ksPass != null && file(ksPath).exists()
    signingConfigs {
        if (hasKey) {
            create("herrero") {
                storeFile = file(ksPath!!)
                storePassword = ksPass
                keyAlias = "herrero"
                keyPassword = ksPass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("herrero") ?: signingConfigs.getByName("debug")
        }
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

tasks.withType<Test>().configureEach {
    testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL; events("failed") }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.5")
    implementation("androidx.navigation:navigation-compose:2.8.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")

    // Visor 3D realista (Filament) y realidad aumentada (ARCore). 2.2.1 es la última versión
    // compatible con Kotlin 2.0 / AGP 8.5 / compileSdk 34 que usa este proyecto.
    implementation("io.github.sceneview:sceneview:2.2.1")
    implementation("io.github.sceneview:arsceneview:2.2.1")

    testImplementation("junit:junit:4.13.2")
    // El org.json de verdad: el de Android viene vacío en las pruebas
    testImplementation("org.json:json:20240303")
}
