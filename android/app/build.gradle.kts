plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.godhand.android"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.godhand.android"
        minSdk = 24
        targetSdk = 34
        // CI передає номер збірки: -PversionCode=N. Локально завжди 1.
        val code = (project.findProperty("versionCode") as String?)?.toInt() ?: 1
        versionCode = code
        versionName = "0.$code"
    }
    buildFeatures { buildConfig = true }
    // Вбудована копія контент-пакета (units.json, sprites.json) лежить в android/content
    sourceSets { getByName("main") { assets.srcDir("../content") } }

    // Один і той самий ключ для кожної збірки, інакше Android не поставить оновлення поверх.
    // Свій ключ можна підставити через змінні середовища (GitHub Secrets).
    signingConfigs {
        create("release") {
            storeFile = file(System.getenv("KEYSTORE_FILE") ?: "godhand-release.jks")
            storePassword = System.getenv("KEYSTORE_PASSWORD") ?: "godhand123"
            keyAlias = System.getenv("KEY_ALIAS") ?: "godhand"
            keyPassword = System.getenv("KEY_PASSWORD") ?: "godhand123"
        }
    }
    buildTypes {
        // debug теж підписуємо release-ключем, щоб дебаг-APK оновлювався тим самим шляхом
        getByName("debug") { signingConfig = signingConfigs.getByName("release") }
        getByName("release") { signingConfig = signingConfigs.getByName("release") }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core:1.13.1")
    // Тести на JVM: пакет game не має android.* і гониться за секунди. org.json потрібен справжній:
    // у юніт-тестах android.jar дає лише заглушки.
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
