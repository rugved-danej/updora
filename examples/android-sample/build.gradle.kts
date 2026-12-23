import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val versionProps = Properties().apply {
    val file = rootProject.file("version.properties")
    if (file.isFile) file.inputStream().use(::load)
}
val sampleVersionCode = versionProps.getProperty("VERSION_CODE", "1").toIntOrNull() ?: 1
val sampleVersionName = versionProps.getProperty("VERSION_NAME", "1.0.0")

android {
    namespace = "dev.rugved.updora.sample"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "dev.rugved.updora.sample"
        minSdk = 26
        targetSdk = 36
        versionCode = sampleVersionCode
        versionName = sampleVersionName
    }

    buildTypes {
        release {
            // Keep release APK directly installable for testers without a custom keystore
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":updora"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)
}
