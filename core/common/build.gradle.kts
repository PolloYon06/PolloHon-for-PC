import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

plugins {
    alias(mihonx.plugins.kotlin.multiplatform)
    alias(mihonx.plugins.spotless)

    alias(libs.plugins.metro)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    android {
        namespace = "eu.kanade.tachiyomi.core.common"
    }

    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
            "-opt-in=kotlinx.serialization.ExperimentalSerializationApi",
        )
    }

    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.metro)
            implementation(projects.i18n)

            api(libs.rxJava)

            api(libs.okhttp.core)
            api(libs.okhttp.logging)
            api(libs.okhttp.brotli)
            api(libs.okhttp.dnsOverHttps)
            api(libs.okio)

            api(libs.apollo)

            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.serialization.json)
            api(libs.kotlinx.serialization.jsonOkio)

            implementation(libs.jsoup)
            implementation(libs.natural.comparator)
            implementation(libs.metro.runtime)
        }

        androidMain.dependencies {
            implementation(libs.image.decoder)
            implementation(libs.unifile)
            implementation(libs.archive)
            api(libs.androidx.preference)
            implementation(libs.androidx.webkit)
            implementation(libs.quickJs)
        }

        jvmMain.dependencies {
            implementation(libs.rhino)
        }

        jvmTest.dependencies {
            implementation(libs.bundles.test)
            implementation(libs.kotlinx.coroutines.test)
            runtimeOnly(libs.junit.platform.launcher)
        }
    }
}
