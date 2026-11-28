package com.godhand.android

import android.app.Activity
import android.os.Bundle

class MainActivity : Activity() {
    private lateinit var view: GameView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        view = GameView(this)
        setContentView(view)
    }

    override fun onResume() { super.onResume(); view.start() }
    override fun onPause() { super.onPause(); view.stop() }
}
