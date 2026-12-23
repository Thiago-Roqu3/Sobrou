import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
    id("com.google.devtools.ksp") version "2.3.9"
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
    implementation("net.zetetic:sqlcipher-android:4.22.0@aar")
    implementation("androidx.biometric:biometric:1.1.0")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    androidTestImplementation(libs.androidx.testRunner)
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4:1.13.0")
    testImplementation("androidx.compose.ui:ui-test-junit4:1.13.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.13.0")
    testImplementation(libs.kotlin.testJunit)
    testImplementation("org.robolectric:robolectric:4.18.1")
    ksp("androidx.room:room-compiler:2.8.4")
    implementation(libs.compose.material3)
    implementation(libs.compose.foundation)
    implementation("androidx.compose.material:material-icons-core:1.7.8")
    implementation(libs.androidx.lifecycle.viewmodelCompose)
    implementation(libs.androidx.lifecycle.runtimeCompose)
    implementation("androidx.room:room-runtime:2.8.4")
    implementation("androidx.datastore:datastore-preferences:1.2.0")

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
        versionCode = 2
        versionName = "1.1"
    }

    androidResources {
        // Mantém só os idiomas pt e en vindos das bibliotecas
        localeFilters += listOf("pt", "en")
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
                "proguard-rules.pro"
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