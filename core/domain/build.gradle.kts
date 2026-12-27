import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Pure Kotlin game rules: no Android dependencies, fully unit-testable.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    // Workouts, own exercises and running sessions are stored as JSON.
    api(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
}
