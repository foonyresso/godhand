package com.godhand.android.api

import android.app.Activity
import android.view.View

/**
 * Контракт оболонки (APK) і коду гри (game.apk).
 *
 * Оболонка: вікно, дозволи, оновлення, завантаження коду. Майже не змінюється.
 * Код гри: усе інше (екрани, симуляція, малювання). Оновлюється шматком без нового APK.
 *
 * Змінили щось у цьому файлі, піднімайте [API_LEVEL]: код гри з вищим API оболонка не візьме,
 * а CI випустить новий APK. Звичайні зміни гри цей файл чіпати не повинні.
 */
const val API_LEVEL = 1

enum class UpdateState { IDLE, CHECKING, UP_TO_DATE, DOWNLOADING, READY, ERROR }

/** Що гра бачить від апдейтера. */
interface UpdateApi {
    val state: UpdateState
    val progress: Float
    val newVersion: Int
    val label: String
    /** Хост каже, чи можна зараз ставити оболонку (ні, поки відкрита партія). */
    var canInstallNow: () -> Boolean
    fun check()
    fun requestInstall()
    /** Викликається при виході в меню: поставити оновлення, яке вже завантажене. */
    fun tryAutoInstall()
    fun statusText(): String?
}

/** Що оболонка дає грі. */
interface GameHost {
    val updater: UpdateApi
    /** versionCode оболонки (APK). */
    val shellVersion: Int
    /** Номер контент-пакета, з якого завантажено код (0 = вбудований в APK). */
    val packageVersion: Int
    /** Файл контенту: завантажений, а якщо нема, вбудований в APK. */
    fun content(name: String): ByteArray?
    /** Лише завантажений файл (без вбудованого). */
    fun downloaded(name: String): ByteArray?
    /** Лише вбудований в APK файл. */
    fun bundled(name: String): ByteArray?
    /** Прибрати всі завантажені файли контенту (коли вони биті). */
    fun clearDownloaded()
    fun exit()
}

/** Один запущений екземпляр гри. */
interface GameInstance {
    val view: View
    val inMenu: Boolean
    fun start()
    fun stop()
    /** true, якщо гра сама обробила «назад». */
    fun onBack(): Boolean
    /** Контент змінився на диску: перечитати без перезапуску. */
    fun reloadContent()
    fun showCrash(text: String?)
}

/** Точка входу, яку оболонка знаходить за назвою класу з маніфесту. */
interface GameEntry {
    fun create(activity: Activity, host: GameHost): GameInstance
}
