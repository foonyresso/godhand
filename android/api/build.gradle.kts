plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

// Тонкий контракт між оболонкою (APK) і кодом гри (game.apk). Він потрапляє в APK
// і майже ніколи не змінюється: змінили його, треба підняти API_LEVEL і випустити новий APK.
android {
    namespace = "com.godhand.android.api"
    compileSdk = 34
    defaultConfig { minSdk = 24 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    compileOnly("org.jetbrains.kotlin:kotlin-stdlib:1.9.24")
}
