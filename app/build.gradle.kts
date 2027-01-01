plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.laluan.my"
    compileSdk = 36
    buildToolsVersion = "35.0.0"
    defaultConfig {
        applicationId = "com.laluan.my"
        minSdk = 26
        targetSdk = 35
        versionCode = 39
        versionName = "0.9.4-alpha.1"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.10.00"))
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.material3:material3:1.5.0-alpha01")
    implementation("org.maplibre.gl:android-sdk-opengl:13.8.0")
}

// Use the same release notes in the offline history and the release workflow.
val releaseDocuments = tasks.register<Sync>("releaseDocuments") {
    from(rootProject.projectDir) { include("CHANGELOG.md", "LICENSE", "NOTICE") }
    into(layout.buildDirectory.dir("generated/releaseDocs"))
}
android.sourceSets["main"].assets.srcDir(releaseDocuments)
tasks.named("preBuild").configure { dependsOn(releaseDocuments) }
