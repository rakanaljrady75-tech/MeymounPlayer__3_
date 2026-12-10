plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.meymoun.player"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.meymoun.player"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }
    // نفس مفتاح assets/sign حتى يثبّت زر «تثبيت» فوق التطبيق مباشرة
    signingConfigs {
        create("klash") { storeFile = file("klash.p12"); storeType = "pkcs12"; storePassword = "klash123"; keyAlias = "klash"; keyPassword = "klash123" }
    }
    buildTypes {
        getByName("debug") { signingConfig = signingConfigs.getByName("klash") }
        getByName("release") { signingConfig = signingConfigs.getByName("klash") }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    lint { abortOnError = false }
}
dependencies {
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")
    implementation("androidx.media3:media3-session:1.4.1")
    implementation("androidx.viewpager2:viewpager2:1.1.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.core:core:1.13.1")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("com.android.tools.build:apksig:8.5.2")
    implementation("com.github.bumptech.glide:glide:4.16.0")
}
