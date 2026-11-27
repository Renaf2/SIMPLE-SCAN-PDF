plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.simplescan.pdf"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.simplescan.pdf"
        minSdk = 26
        targetSdk = 35
        versionCode = 5
        versionName = "1.4"
    }

    buildTypes {
        release {
            // Réduction de code désactivée : la bibliothèque de fusion de PDF (PdfBox)
            // utilise des mécanismes que le réducteur pourrait casser sans qu'on le voie.
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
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

    // Ne pas inclure le bloc de métadonnées de dépendances chiffré dans l'APK
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")

    // Scanner de documents de Google ML Kit (via les services Google Play)
    implementation("com.google.android.gms:play-services-mlkit-document-scanner:16.0.0")

    // Lecture du texte (OCR) : modèle latin embarqué dans l'application, fonctionne hors ligne
    implementation("com.google.mlkit:text-recognition:16.0.1")

    // Fusion de PDF, entièrement sur le téléphone
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
}
