package com.smartglass.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

class AndroidHiltConventionPlugin : Plugin<Project> {

    override fun apply(target: Project) {

        with(target) {

            if (!pluginManager.hasPlugin("com.google.dagger.hilt.android")) {
                pluginManager.apply("com.google.dagger.hilt.android")
            }

            if (!pluginManager.hasPlugin("com.google.devtools.ksp")) {
                pluginManager.apply("com.google.devtools.ksp")
            }

            dependencies {

                add(
                    "implementation",
                    "com.google.dagger:hilt-android:2.54"
                )

                add(
                    "ksp",
                    "com.google.dagger:hilt-compiler:2.54"
                )
            }
        }
    }
}
