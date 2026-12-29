plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
val pocketVersion = providers.gradleProperty("pocketpayVersion").get()
val pocketParts = pocketVersion.split(".").map { it.toInt() }
val keystorePath: String? = System.getenv("POCKETPAY_KEYSTORE_FILE")
android {
    namespace = "com.tradershohan.pocketpay"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.tradershohan.pocketpay"
        minSdk = 26
        targetSdk = 35
        versionCode = pocketParts[0] * 10000 + pocketParts[1] * 100 + pocketParts[2]
        versionName = pocketVersion
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    signingConfigs {
        if (keystorePath != null) create("release") {
            storeFile = file(keystorePath)
            storePassword = System.getenv("POCKETPAY_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("POCKETPAY_KEY_ALIAS")
            keyPassword = System.getenv("POCKETPAY_KEY_PASSWORD")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            // Without the owner's key (local checks) the build is debug-signed and must not be published.
            signingConfig = signingConfigs.getByName(if (keystorePath != null) "release" else "debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    testOptions { unitTests.isReturnDefaultValues = true }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.google.zxing:core:3.5.3")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
