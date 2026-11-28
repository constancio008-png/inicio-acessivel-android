plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "br.com.arquivosacessiveis"
    compileSdk = 35

    defaultConfig {
        applicationId = "br.com.arquivosacessiveis"
        minSdk = 26
        targetSdk = 35
        versionCode = 11
        versionName = "1.1"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
}
