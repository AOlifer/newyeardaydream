package io.github.aolifer.newyeardaydream.dream

import android.service.dreams.DreamService
import io.github.aolifer.newyeardaydream.scene.SceneView

/**
 * Заставка Android (Daydream): система запускает её сама, когда телевизор долго бездействует.
 * Любое нажатие на пульте закрывает заставку — так устроена система, и мы это не меняем.
 */
class NewYearDreamService : DreamService() {

    private var sceneView: SceneView? = null

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // Неинтерактивная заставка: она не реагирует на нажатия, пока экран не «проснётся».
        isInteractive = false
        isFullscreen = true
        // По умолчанию заставки система затемняет; наша должна быть яркой.
        isScreenBright = true

        sceneView = SceneView(this).also { setContentView(it) }
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        sceneView?.start()
    }

    override fun onDreamingStopped() {
        sceneView?.stop()
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        sceneView?.stop()
        sceneView = null
        super.onDetachedFromWindow()
    }
}
