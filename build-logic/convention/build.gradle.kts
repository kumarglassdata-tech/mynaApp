plugins {
    `kotlin-dsl`
}

group = "com.smartglass.buildlogic"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
}

dependencies {
    implementation("com.android.tools.build:gradle:9.2.1")
    implementation("org.jetbrains.kotlin:kotlin-gradle-plugin:2.2.10")
    implementation("com.google.devtools.ksp:com.google.devtools.ksp.gradle.plugin:2.3.2")
    implementation("com.google.dagger:hilt-android-gradle-plugin:2.54")
}

gradlePlugin {
    plugins {
        register("androidLibrary") {
            id = "smartglass.android.library"
            implementationClass = "com.smartglass.buildlogic.AndroidLibraryConventionPlugin"
        }
        register("androidCompose") {
            id = "smartglass.android.compose"
            implementationClass = "com.smartglass.buildlogic.AndroidComposeConventionPlugin"
        }
        register("androidHilt") {
            id = "smartglass.android.hilt"
            implementationClass = "com.smartglass.buildlogic.AndroidHiltConventionPlugin"
        }
    }
}
