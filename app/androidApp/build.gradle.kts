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

val testAppId = "ca-app-pub-3940256099942544~3347511713"
val testBannerId = "ca-app-pub-3940256099942544/9214589741"
val liveAppId = providers.gradleProperty("sobrouAdMobAppId").orNull
val liveBannerId = providers.gradleProperty("sobrouAdMobBannerId").orNull
require((liveAppId == null && liveBannerId == null) ||
    (liveAppId?.matches(Regex("ca-app-pub-[0-9]{16}~[0-9]{10}")) == true &&
     liveBannerId?.matches(Regex("ca-app-pub-[0-9]{16}/[0-9]{10}")) == true &&
     liveAppId.substringBefore('~') == liveBannerId.substringBefore('/'))) {
    "Configure os dois IDs do AdMob da mesma conta ou remova ambos para testar."
}

dependencies {
    implementation("com.google.android.gms:play-services-ads:25.6.0")
    implementation("com.google.android.ump:user-messaging-platform:4.0.0")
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
        versionCode = 13
        versionName = "0.1.0-beta"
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
            manifestPlaceholders["admobAppId"] = testAppId
            buildConfigField("String", "BANNER_ID", "\"$testBannerId\"")
            if (isolatedTests) applicationIdSuffix = ".isolatedtests"
        }
        release {
            manifestPlaceholders["admobAppId"] = liveAppId ?: testAppId
            buildConfigField("String", "BANNER_ID", "\"${liveBannerId ?: testBannerId}\"")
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
        buildConfig = true
        compose = true
    }
}