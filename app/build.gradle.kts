// ==============================================================================
// FILE: app/build.gradle.kts
// ==============================================================================
// DESCRIPTION:
//   This is the build script for the main application module (:app).
//   It configures application-specific settings like package name, SDK versions,
//   build types, and module-level dependencies.
//
// INITIALIZATION:
//   - Applies required Android and Kotlin plugins.
//   - Defines Android-specific configurations (namespace, SDKs, buildTypes).
//   - Declares module-level dependencies via the Version Catalog (libs).
//
// RELATED FILES & LINKS:
//   - build.gradle.kts (Root): Shared plugin declarations.
//   - libs.versions.toml  : Source for dependency and plugin versions.
//   - MainActivity.kt     : The primary entry point for this module.
//
// WHEN TO MODIFY:
//   - When adding new libraries or features to the app module.
//   - When updating SDK versions or build configurations.
//   - When adding or modifying build variants (debug/release).
// ==============================================================================

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.smartglass.ai"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.smartglass.ai"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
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
    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:domain"))
    implementation(project(":engine:ai"))
    implementation(project(":engine:glasses"))
    implementation(project(":engine:media"))
    implementation(project(":engine:realtime"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.navigation.compose)
    implementation(libs.camerax.view)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.service)

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.android.compiler)

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}