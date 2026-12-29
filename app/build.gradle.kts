import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Firebase chỉ bật khi đã có app/google-services.json (tải từ Firebase Console).
// Chưa có file này, app chạy chế độ demo với dữ liệu mẫu trong máy.
// Bản demo để thử giao diện (cả quản trị) không cần đăng nhập: ./gradlew assembleDebug -Pdemo
// Bỏ qua Firebase, đổi mã ứng dụng thành ...bakery.demo để cài song song với bản thật.
val demoBuild = project.hasProperty("demo")
val hasFirebaseConfig = file("google-services.json").exists() && !demoBuild
if (hasFirebaseConfig) apply(plugin = "com.google.gms.google-services")

val localPropsTop = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

android {
    namespace = "vn.nguyenbao.bakery"
    compileSdk = 35

    defaultConfig {
        applicationId = if (demoBuild) "vn.nguyenbao.bakery.demo" else "vn.nguyenbao.bakery"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Địa chỉ máy chủ dựng 3D (gradle.properties). Chỉ là địa chỉ, không phải khoá.
        // Đăng nhập Facebook: mã ứng dụng lấy từ local.properties (facebook.appId, facebook.clientToken); để trống thì ẩn nút
        resValue("string", "facebook_app_id", localPropsTop.getProperty("facebook.appId") ?: "")
        resValue("string", "facebook_client_token", localPropsTop.getProperty("facebook.clientToken") ?: "")
        buildConfigField("String", "MODEL3D_URL", "\"${providers.gradleProperty("model3d.url").getOrElse("")}\"")
    }

    // Mã debug App Check đã đăng ký trong Firebase Console (đặt trong local.properties, không đưa lên git):
    // bản debug cài trên điện thoại thật dùng được AI mà không phải đọc Logcat để đăng ký mã mới.
    val localProps = Properties().apply {
        rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
    }
    // Khoá ký bản debug dùng chung cho cả nhóm (app/debug.keystore, lấy ở thư mục Drive của dự án, không đưa lên git):
    // đăng nhập Google/Facebook gắn với dấu vân tay khoá ký, máy nào build bằng khoá này cũng đăng nhập được.
    val sharedDebugKey = file("debug.keystore")
    signingConfigs {
        if (sharedDebugKey.exists()) create("sharedDebug") {
            storeFile = sharedDebugKey; storePassword = "android"; keyAlias = "androiddebugkey"; keyPassword = "android"
        }
    }
    buildTypes {
        getByName("debug") {
            if (sharedDebugKey.exists()) signingConfig = signingConfigs.getByName("sharedDebug")
            // Đăng nhập một chạm khi chạy bản thật trên máy mình: thêm -Pquick lúc build, tài khoản lấy từ local.properties
            // (quick.admin=email|mật khẩu, quick.customer=email|mật khẩu). APK build kiểu này chứa mật khẩu, KHÔNG gửi cho ai.
            fun quick(who: String) = if (project.hasProperty("quick")) localProps.getProperty("quick.$who").orEmpty().replace("\\", "\\\\").replace("\"", "\\\"") else ""
            buildConfigField("String", "QUICK_ADMIN", "\"" + quick("admin") + "\"")
            buildConfigField("String", "QUICK_CUSTOMER", "\"" + quick("customer") + "\"")
            buildConfigField("String", "APPCHECK_DEBUG_TOKEN", "\"" + (localProps.getProperty("appcheck.debugToken") ?: "") + "\"")
        }
        release {
            buildConfigField("String", "QUICK_ADMIN", "\"\""); buildConfigField("String", "QUICK_CUSTOMER", "\"\"")
            // Thu gọn và làm rối mã (R8): APK nhỏ hơn, khó dịch ngược hơn
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Chưa có khoá ký release riêng thì tạm ký bằng khoá debug chung để cài thử được.
            // Đưa lên Google Play cần khoá release riêng (do chủ tiệm tạo và giữ), đặt trong local.properties.
            if (file("debug.keystore").exists()) signingConfig = signingConfigs.getByName("sharedDebug")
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
    // Đăng nhập Google (Credential Manager) và Facebook
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("com.facebook.android:facebook-login:17.0.2")
    // Mã QR chuyển khoản cọc (VietQR) tạo trong máy; nhắc đơn mới / báo giá chạy nền
    implementation("com.google.zxing:core:3.5.3")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-messaging") // đánh thức app để báo ngay khi app đã tắt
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
