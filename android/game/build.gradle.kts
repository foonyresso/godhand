plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Код гри: екрани, симуляція, малювання. Збирається в game.apk (лише classes.dex), який оболонка
// вантажить через DexClassLoader. Оновлюється окремо від APK оболонки. Не ставиться як застосунок.
android {
    namespace = "com.godhand.android.gamecode"
    compileSdk = 34
    testOptions {
        unitTests.all { it.testLogging { events("failed"); exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL; showStandardStreams = true } }
    }

    defaultConfig {
        applicationId = "com.godhand.gamecode"
        minSdk = 24
        targetSdk = 34
        // Фіксований номер: хеш game.apk не залежить від номера збірки, тож незмінний код не перекачується
        versionCode = 1
        versionName = "game"
    }
    // Підписуємо тим самим ключем, що й оболонку: оболонка бере код лише з таким підписом
    signingConfigs {
        create("release") {
            storeFile = file("../app/godhand-release.jks")
            storePassword = System.getenv("KEYSTORE_PASSWORD") ?: "godhand123"
            keyAlias = System.getenv("KEY_ALIAS") ?: "godhand"
            keyPassword = System.getenv("KEY_PASSWORD") ?: "godhand123"
            enableV1Signing = true
        }
    }
    buildTypes {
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
    // Контракт і stdlib приходять з оболонки, у game.apk їх немає
    compileOnly(project(":api"))
    compileOnly("org.jetbrains.kotlin:kotlin-stdlib:1.9.24")
    testImplementation(project(":api"))
    testImplementation("org.jetbrains.kotlin:kotlin-stdlib:1.9.24")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
