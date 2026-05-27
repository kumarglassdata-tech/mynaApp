// ==============================================================================
// FILE: build.gradle.kts (Root)
// ==============================================================================
// DESCRIPTION:
//   This is the top-level build script for the entire project. It is used to
//   declare plugins and configuration options common to all sub-modules.
//
// INITIALIZATION:
//   - Declares and applies build plugins without applying them to the root.
//   - (Optional) Configures common sub-project behaviors.
//
// RELATED FILES & LINKS:
//   - settings.gradle.kts : Defines module structure and plugin sources.
//   - libs.versions.toml  : Centralized version and dependency management.
//   - app/build.gradle.kts: Example of a module-level build script.
//
// WHEN TO MODIFY:
//   - When adding a new build-wide plugin or tool (e.g., Detekt, KTLint).
//   - When adjusting versions for plugins that are not in the Version Catalog.
//   - When adding shared logic that applies across multiple modules.
// ==============================================================================

plugins {
    alias(libs.plugins.android.application)     apply false
    alias(libs.plugins.android.library)         apply false
    alias(libs.plugins.kotlin.android)          apply false
    alias(libs.plugins.kotlin.jvm)              apply false
    alias(libs.plugins.kotlin.multiplatform)    apply false
    alias(libs.plugins.kotlin.serialization)    apply false
    alias(libs.plugins.kotlin.parcelize)        apply false
    alias(libs.plugins.kotlin.compose)          apply false
    alias(libs.plugins.hilt)                    apply false
    alias(libs.plugins.ksp)                     apply false
    alias(libs.plugins.room)                    apply false
    alias(libs.plugins.navigation.safeargs)     apply false
    alias(libs.plugins.detekt)                  apply false
    alias(libs.plugins.ktlint)                  apply false
    alias(libs.plugins.android.built.in1.kotlin) apply false
}
