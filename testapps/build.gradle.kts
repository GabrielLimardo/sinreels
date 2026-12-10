// Apps FALSAS solo para probar SinReels en el emulador. No instalar en un móvil real.
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.sinreels.fake"
    compileSdk = 35
    defaultConfig {
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "test"
    }
    flavorDimensions += "app"
    productFlavors {
        create("instagram") {
            applicationId = "com.instagram.android"
            resValue("string", "fake_name", "IG Falso")
            buildConfigField("String", "SHORT_ID", "\"clips_viewer_view_pager\"")
        }
        create("tiktok") {
            applicationId = "com.zhiliaoapp.musically"
            resValue("string", "fake_name", "TikTok Falso")
            buildConfigField("String", "SHORT_ID", "\"none\"")
        }
        create("youtube") {
            applicationId = "app.revanced.android.youtube"
            resValue("string", "fake_name", "YT Falso")
            buildConfigField("String", "SHORT_ID", "\"reel_recycler\"")
        }
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
