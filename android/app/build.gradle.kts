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
    // Вбудована копія контент-пакета (JSON) лежить в android/content, вбудований код гри (game.apk) генерується
    sourceSets { getByName("main") { assets.srcDir("../content"); assets.srcDir(layout.buildDirectory.dir("generated/gameAssets")) } }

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

// Кладемо зібраний код гри в assets як вбудовану копію: свіжий APK завжди працює без мережі
val embedGame = tasks.register<Copy>("embedGame") {
    dependsOn(":game:assembleRelease")
    from(project(":game").layout.buildDirectory.dir("outputs/apk/release")) { include("*.apk"); rename { "game.apk" } }
    into(layout.buildDirectory.dir("generated/gameAssets"))
}
tasks.configureEach {
    if (name != "embedGame" && (name.contains("lint", ignoreCase = true) || (name.startsWith("merge") && name.endsWith("Assets")))) dependsOn(embedGame)
}

dependencies {
    implementation(project(":api"))
    implementation("org.jetbrains.kotlin:kotlin-stdlib:1.9.24")
    implementation("androidx.core:core:1.13.1")
}
