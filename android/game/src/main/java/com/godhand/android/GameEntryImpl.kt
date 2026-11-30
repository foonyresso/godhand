package com.godhand.android

import android.app.Activity
import android.view.View
import com.godhand.android.api.GameEntry
import com.godhand.android.api.GameHost
import com.godhand.android.api.GameInstance
import com.godhand.android.ui.RotatedFrame

/** Точка входу коду гри: оболонка створює її за назвою з маніфесту пакета. */
class GameEntryImpl : GameEntry {
    override fun create(activity: Activity, host: GameHost): GameInstance {
        GameContent.init(host)
        GameContent.load()
        val view = GameView(activity, host.updater) { host.exit() }
        val frame = RotatedFrame(activity, view) // картинка завжди горизонтальна, телефон крутиться вільно
        return object : GameInstance {
            override val view: View get() = frame
            override val inMenu: Boolean get() = view.inMenu
            override fun start() = view.start()
            override fun stop() = view.stop()
            override fun onBack(): Boolean = view.onBack()
            override fun reloadContent() = GameContent.load()
            override fun showCrash(text: String?) { view.crash = text }
        }
    }
}
