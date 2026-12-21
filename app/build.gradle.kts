plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.termux.x"
    compileSdk = 35
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    defaultConfig {
        applicationId = "com.marcus1337x.termuxfs"
        minSdk = 31
        targetSdk = 35
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toInt() ?: 1
        versionName = "1.0"
    }
    buildTypes.getByName("release") {
        isMinifyEnabled = true
        isShrinkResources = true
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
    }
    buildFeatures { compose = true }
    packaging { jniLibs.useLegacyPackaging = true }
    val key = System.getenv("APK_KEY")
    if (key != null) {
        signingConfigs.create("distribution") {
            storeFile = file(key)
            storePassword = System.getenv("APK_PASSWORD")
            keyAlias = "termuxfs"
            keyPassword = storePassword
        }
        buildTypes.getByName("release").signingConfig = signingConfigs.getByName("distribution")
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.06.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("org.apache.commons:commons-compress:1.28.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.1")
    implementation("org.commonmark:commonmark-ext-github:0.33.0")
    implementation("com.caverock:androidsvg-aar:1.4")
    implementation("io.legere:pdfiumandroid:1.0.35")
    implementation("org.jsoup:jsoup:1.21.2")
    implementation("org.tukaani:xz:1.10")
    testImplementation("junit:junit:4.13.2")
}
