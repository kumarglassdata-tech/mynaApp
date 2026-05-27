package com.smartglass.buildlogic

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType

class AndroidComposeConventionPlugin : Plugin<Project> {

    override fun apply(target: Project) {

        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")

            val extension = extensions.getByType<CommonExtension>()

            extension.apply {
                buildFeatures.compose = true
            }

            dependencies {

                add(
                    "implementation",
                    platform("androidx.compose:compose-bom:2024.06.00")
                )

                add(
                    "implementation",
                    "androidx.compose.ui:ui"
                )

                add(
                    "implementation",
                    "androidx.compose.material3:material3"
                )

                add(
                    "implementation",
                    "androidx.compose.ui:ui-tooling-preview"
                )

                add(
                    "debugImplementation",
                    "androidx.compose.ui:ui-tooling"
                )
            }
        }
    }
}
