// ==============================================================================
// FILE: settings.gradle.kts
// ==============================================================================
// DESCRIPTION:
//   This file defines the multi-module project structure and manages
//   the settings for the Gradle build, such as plugin repositories
//   and dependency resolution strategies.
//
// INITIALIZATION:
//   - Sets the root project name.
//   - Configures plugin management and repository resolution.
//   - Includes all modules/subprojects in the build.
//
// RELATED FILES & LINKS:
//   - build.gradle.kts    : Root and module-level build scripts.
//   - gradle.properties   : Global properties used during configuration.
//   - libs.versions.toml  : Centralized dependency version management.
//
// WHEN TO MODIFY:
//   - When adding or removing a module (subproject).
//   - When changing repository locations for plugins or dependencies.
//   - When adjusting centralized dependency resolution modes.
// ==============================================================================

pluginManagement {
    includeBuild("build-logic/convention")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
        gradlePluginPortal()
    }
}

rootProject.name = "smartGlassApp"

// ── App Shell ──────────────────────────────────────────────────
include(":app")

// ── Core Modules ───────────────────────────────────────────────
include(":core:common")
include(":core:domain")
include(":core:data")
include(":core:network")
include(":core:database")
include(":core:ui")
include(":core:testing")
include(":core:di")

// ── Engine Modules ─────────────────────────────────────────────
include(":engine:realtime")
include(":engine:media")
include(":engine:ai")
include(":engine:glasses")

// ── Feature Modules ────────────────────────────────────────────
include(":feature:auth")
include(":feature:session")
include(":feature:recommendations")
include(":feature:profile")
include(":feature:settings")
include(":feature:diagnostics")
include(":core:domain:realtime")
