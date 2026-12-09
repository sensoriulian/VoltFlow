plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "ro.militari.tura3alarme"
    compileSdk = 34

    defaultConfig {
        applicationId = "ro.militari.programture"
        minSdk = 26
        targetSdk = 34
        versionCode = 8
        versionName = "1.7"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    val ksFile = System.getenv("SIGNING_KEYSTORE_FILE")
    val ksPass = System.getenv("SIGNING_PASSWORD")
    if (ksFile != null && ksPass != null) {
        signingConfigs {
            create("fixed") {
                storeFile = file(ksFile)
                storePassword = ksPass
                keyAlias = "programture"
                keyPassword = ksPass
            }
        }
    }

    buildTypes {
        if (ksFile != null && ksPass != null) {
            getByName("debug") { signingConfig = signingConfigs.getByName("fixed") }
        }
        release {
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
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.10"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation(platform("androidx.compose:compose-bom:2024.02.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
}
