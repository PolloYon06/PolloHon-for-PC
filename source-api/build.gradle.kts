import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

plugins {
    alias(mihonx.plugins.kotlin.multiplatform)
    alias(mihonx.plugins.spotless)

    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose.compiler)
}

kotlin {
    android {
        namespace = "eu.kanade.tachiyomi.source"
    }

    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.common)

            implementation(libs.kotlinx.serialization.json)
            implementation(libs.injekt)
            implementation(libs.rxJava)
            implementation(libs.jsoup)
            implementation(libs.compose.runtime)
        }

        val androidJvmMain by creating {
            dependsOn(commonMain.get())
        }

        androidMain {
            dependsOn(androidJvmMain)
            dependencies {
                implementation(libs.androidx.preference)
            }
        }

        jvmMain {
            dependsOn(androidJvmMain)
            dependencies {
                implementation(projects.extensionShim)
            }
        }
    }
}
