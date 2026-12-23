import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.sinreels.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.sinreels.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 10
        versionName = "2.5.2"
    }

    // Firmas (no se comparten; ver README):
    //  - "phone": la de la versión "full" que instalas tú directamente (keystore.properties).
    //  - "upload": la de subida a Google Play para la versión "play" (keystore/upload.properties).
    fun props(path: String) = Properties().apply {
        val f = rootProject.file(path)
        if (f.exists()) f.inputStream().use { load(it) }
    }
    val phoneKey = props("keystore.properties")
    val uploadKey = props("keystore/upload.properties")
    signingConfigs {
        if (phoneKey.getProperty("storeFile") != null) create("phone") {
            storeFile = rootProject.file(phoneKey.getProperty("storeFile"))
            storePassword = phoneKey.getProperty("storePassword")
            keyAlias = phoneKey.getProperty("keyAlias")
            keyPassword = phoneKey.getProperty("keyPassword")
        }
        if (uploadKey.getProperty("storeFile") != null) create("upload") {
            storeFile = rootProject.file(uploadKey.getProperty("storeFile"))
            storePassword = uploadKey.getProperty("storePassword")
            keyAlias = uploadKey.getProperty("keyAlias")
            keyPassword = uploadKey.getProperty("keyPassword")
        }
    }

    buildFeatures { buildConfig = true }

    // Dos versiones:
    //  - full: la tuya, instalada directamente. Incluye la protección que te saca de
    //    "Desinstalar / Forzar detención / desactivar accesibilidad" (salvo en pausa).
    //  - play: para Google Play. Su política no permite usar accesibilidad para impedir
    //    desinstalar o desactivar apps, así que esa protección no va incluida.
    flavorDimensions += "dist"
    productFlavors {
        create("full") {
            dimension = "dist"
            buildConfigField("boolean", "ANTI_TAMPER", "true")
            // Compilada por uno mismo o descargada de GitHub: premium incluido (GPL; se apoya con donaciones).
            buildConfigField("boolean", "PREMIUM_FREE", "true")
            signingConfig = signingConfigs.findByName("phone")
        }
        create("play") {
            dimension = "dist"
            buildConfigField("boolean", "ANTI_TAMPER", "false")
            // En Google Play, Plus se activa desde la Play Console (producto "plus"); ver Store.kt.
            buildConfigField("boolean", "PREMIUM_FREE", "false")
            signingConfig = signingConfigs.findByName("upload")
        }
    }

    buildTypes {
        release {
            // Optimizada: R8 elimina código sin usar y reduce la APK.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    // Solo en la versión play: compras de SinReels Plus y donaciones (sin internet ni backend).
    "playImplementation"("com.android.billingclient:billing:8.3.0")
    testImplementation("junit:junit:4.13.2")
    // org.json real en los tests de JVM (en Android ya viene incluido).
    testImplementation("org.json:json:20240303")
}
