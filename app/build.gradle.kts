plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.example.uketuner"
    compileSdk = 35
    defaultConfig {
        applicationId = "io.github.muzsielod.uketuner"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }
    signingConfigs {
        create("release") {
            val storePath = providers.environmentVariable("UKE_RELEASE_STORE_FILE").orNull
            val storePass = providers.environmentVariable("UKE_RELEASE_STORE_PASSWORD").orNull
            val keyName = providers.environmentVariable("UKE_RELEASE_KEY_ALIAS").orNull
            val keyPass = providers.environmentVariable("UKE_RELEASE_KEY_PASSWORD").orNull
            if (listOf(storePath, storePass, keyName, keyPass).all { !it.isNullOrBlank() }) {
                storeFile = file(storePath!!)
                storePassword = storePass
                keyAlias = keyName
                keyPassword = keyPass
            }
        }
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            val signingValuesPresent = listOf(
                "UKE_RELEASE_STORE_FILE", "UKE_RELEASE_STORE_PASSWORD",
                "UKE_RELEASE_KEY_ALIAS", "UKE_RELEASE_KEY_PASSWORD"
            ).all { !providers.environmentVariable(it).orNull.isNullOrBlank() }
            if (signingValuesPresent) signingConfig = signingConfigs.getByName("release")
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    testImplementation("junit:junit:4.13.2")
}
