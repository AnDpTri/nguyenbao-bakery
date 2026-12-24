import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Firebase chỉ bật khi đã có app/google-services.json (tải từ Firebase Console).
// Chưa có file này, app chạy chế độ demo với dữ liệu mẫu trong máy.
val hasFirebaseConfig = file("google-services.json").exists()
if (hasFirebaseConfig) apply(plugin = "com.google.gms.google-services")

android {
    namespace = "vn.nguyenbao.bakery"
    compileSdk = 35

    defaultConfig {
        applicationId = "vn.nguyenbao.bakery"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Địa chỉ máy chủ dựng 3D (gradle.properties). Chỉ là địa chỉ, không phải khoá.
        buildConfigField("String", "MODEL3D_URL", "\"${providers.gradleProperty("model3d.url").getOrElse("")}\"")
    }

    // Mã debug App Check đã đăng ký trong Firebase Console (đặt trong local.properties, không đưa lên git):
    // bản debug cài trên điện thoại thật dùng được AI mà không phải đọc Logcat để đăng ký mã mới.
    val localProps = Properties().apply {
        rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
    }
    buildTypes {
        getByName("debug") {
            buildConfigField("String", "APPCHECK_DEBUG_TOKEN", "\"" + (localProps.getProperty("appcheck.debugToken") ?: "") + "\"")
        }
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("io.coil-kt:coil-compose:2.7.0")
    // Xem mô hình 3D (GLB) bằng <model-viewer> trong WebView
    implementation("androidx.webkit:webkit:1.12.1")

    // Firebase: Authentication, Cloud Firestore, Cloud Storage, Firebase AI Logic (Gemini)
    implementation(platform("com.google.firebase:firebase-bom:33.16.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-storage")
    implementation("com.google.firebase:firebase-functions")
    implementation("com.google.firebase:firebase-ai")
    // App Check: chỉ app thật mới gọi được Gemini (Firebase bắt buộc khi bật AI Logic)
    implementation("com.google.firebase:firebase-appcheck-playintegrity")
    debugImplementation("com.google.firebase:firebase-appcheck-debug")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
