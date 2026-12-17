import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

plugins {
    alias(mihonx.plugins.kotlin.multiplatform)
    alias(mihonx.plugins.spotless)

    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.sqldelight)
    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "tachiyomi.data"
    }

    compilerOptions {
        optIn.add("kotlinx.serialization.ExperimentalSerializationApi")
    }

    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    sourceSets {
        commonMain.dependencies {
            implementation(projects.sourceApi)
            implementation(projects.domain)
            implementation(projects.core.common)
            implementation(projects.core.metro)

            implementation(libs.metro.runtime)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.serialization.jsonOkio)
            implementation(libs.kotlinx.serialization.protobuf)
            implementation(libs.injekt)
            implementation(libs.kotlinx.datetime)

            implementation(libs.sqldelight.async)
            implementation(libs.sqldelight.coroutines)
        }

        androidMain.dependencies {
            implementation(libs.androidx.sqlite.bundled)
            implementation(libs.sqldelight.androidxDriver)
            implementation(libs.sqldelight.androidxPaging)
        }

        jvmMain.dependencies {
            implementation(libs.sqldelight.sqliteDriver)
        }
    }
}

sqldelight {
    databases {
        create("Database") {
            packageName.set("tachiyomi.data")
            dialect(libs.sqldelight.sqliteDialect338)
            schemaOutputDirectory.set(project.file("./src/commonMain/sqldelight"))
            generateAsync.set(true)
        }
    }
}
