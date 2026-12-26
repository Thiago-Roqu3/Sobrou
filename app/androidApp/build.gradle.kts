import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
    id("com.google.devtools.ksp") version "2.3.16"
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}

ksp {
    arg("room.schemaLocation", file("schemas").absolutePath)
}

val isolatedTests = providers.gradleProperty("sobrouIsolatedTests").isPresent

dependencies {
    implementation(libs.glanceWidget)
    implementation(libs.workRuntime)
    implementation(libs.sqlcipher)
    implementation(libs.biometric)
    coreLibraryDesugaring(libs.desugarJdk)
    androidTestImplementation(libs.androidx.testRunner)
    androidTestImplementation(libs.androidJunit)
    androidTestImplementation(libs.composeTest)
    // O ServiceLoader precisa encontrar o coletor no mesmo APK das corrotinas.
    if (isolatedTests) debugImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    testImplementation(libs.workTesting)
    testImplementation(libs.composeTest)
    debugImplementation(libs.composeTestManifest)
    testImplementation(libs.kotlin.testJunit)
    testImplementation(libs.robolectric)
    ksp(libs.roomCompiler)
    implementation(libs.compose.material3)
    implementation(libs.compose.foundation)
    implementation(libs.materialIcons)
    implementation(libs.androidx.lifecycle.viewmodelCompose)
    implementation(libs.androidx.lifecycle.runtimeCompose)
    implementation(libs.roomRuntime)
    implementation(libs.dataPreferences)

    implementation(libs.androidx.activity.compose)

    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)
}

android {
    testOptions.unitTests.isIncludeAndroidResources = true
    namespace = "com.sobrou.app"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        applicationId = "com.sobrou.app"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 18
        versionName = "0.1.3-beta"
    }

    bundle { language { enableSplit = false } }

    androidResources {
        localeFilters += listOf("pt", "en", "es", "fr", "it", "de", "pt-rPT", "ja", "ko", "zh")
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            // Remove metadados extras de bibliotecas Kotlin/Coroutines
            excludes += "/META-INF/*.kotlin_module"
            excludes += "/META-INF/versions/**"
        }
    }

    buildTypes {
        debug {
            if (isolatedTests) applicationIdSuffix = ".isolatedtests"
        }
        release {
            // Ativa ofuscação, remoção de código morto e otimização de bytecode (R8)
            isMinifyEnabled = true
            // Remove imagens, XMLs e recursos não referenciados no código
            isShrinkResources = true

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
    }
}