plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.upnp.fakeCall"
    compileSdk {
        version = release(36)
    }

    defaultConfig {
        applicationId = "com.upnp.fakeCall"
        minSdk = 23
        targetSdk = 36
        versionCode = 51
        versionName = "3.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        val keyStorePath = System.getenv("QCALL_KEYSTORE")
            ?: "${System.getProperty("user.home")}/.android/debug.keystore"
        val keyStoreFile = file(keyStorePath)
        if (keyStoreFile.exists()) {
            create("releaseKey") {
                storeFile = keyStoreFile
                storePassword = System.getenv("QCALL_STORE_PASSWORD") ?: "android"
                keyAlias = System.getenv("QCALL_KEY_ALIAS") ?: "androiddebugkey"
                keyPassword = System.getenv("QCALL_KEY_PASSWORD") ?: "android"
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfigs.findByName("releaseKey")?.let { signingConfig = it }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    flavorDimensions += "edition"
    productFlavors {
        // 直发版：GitHub/Gitee 官网直发，保留应用内自更新
        create("direct") {
            dimension = "edition"
        }
        // 商店版：上架华为等应用市场，去掉联网更新，申报"单机APP"
        create("store") {
            dimension = "edition"
        }
    }
}

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
