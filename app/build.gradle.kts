import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    id("com.google.gms.google-services")
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.salman.gpamanager"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.salman.gpamanager"
        minSdk = 26
        targetSdk = 37
        versionCode = 6
        versionName = "4.2.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val keystorePropertiesFile = rootProject.file("keystore.properties")
    if (keystorePropertiesFile.exists()) {
        val keystoreProperties = Properties().apply {
            load(FileInputStream(keystorePropertiesFile))
        }
        val rawStoreFile = keystoreProperties.getProperty("storeFile") ?: ""

        if (rawStoreFile.isBlank()) {
            throw GradleException("keystore.properties is missing storeFile property. Exact format required: storeFile=D:/_LabHub/AndriodStudio/apk/keys/smartgpa.jks")
        }
        if (rawStoreFile.startsWith("\"") || rawStoreFile.startsWith("'") || rawStoreFile.endsWith("\"") || rawStoreFile.endsWith("'")) {
            throw GradleException("storeFile in keystore.properties must not be quoted. Exact format required: storeFile=D:/_LabHub/AndriodStudio/apk/keys/smartgpa.jks")
        }
        if (rawStoreFile.contains("\\")) {
            throw GradleException("storeFile in keystore.properties must use forward slashes (/), not backslashes (\\). Exact format required: storeFile=D:/_LabHub/AndriodStudio/apk/keys/smartgpa.jks")
        }

        val resolvedStoreFile = file(rawStoreFile)
        if (!resolvedStoreFile.exists()) {
            throw GradleException("Keystore file not found at: ${resolvedStoreFile.absolutePath}. Exact format required: storeFile=D:/_LabHub/AndriodStudio/apk/keys/smartgpa.jks")
        }

        signingConfigs {
            create("release") {
                storeFile = resolvedStoreFile
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }

    buildTypes {
        release {
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(platform("com.google.firebase:firebase-bom:33.16.0"))
    implementation("com.google.firebase:firebase-auth") {
        exclude(group = "com.google.android.gms", module = "play-services-measurement-api")
        exclude(group = "com.google.android.gms", module = "play-services-measurement-impl")
    }
    implementation("com.google.firebase:firebase-firestore") {
        exclude(group = "com.google.android.gms", module = "play-services-measurement-api")
        exclude(group = "com.google.android.gms", module = "play-services-measurement-impl")
    }
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}