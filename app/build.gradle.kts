plugins {
    id("com.android.application")
}

android {
    namespace = "net.osinet.webview"
    compileSdk = 36

    defaultConfig {
        applicationId = "net.osinet.webview"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// لا توجد اعتماديات خارجية عمدًا: التطبيق يستخدم WebView وواجهات النظام فقط،
// وبذلك لا نحتاج لتخمين أي أرقام إصدارات مكتبات.
