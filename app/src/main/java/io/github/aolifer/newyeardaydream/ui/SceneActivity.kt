package io.github.aolifer.newyeardaydream.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import io.github.aolifer.newyeardaydream.countdown.DemoTimeSource
import io.github.aolifer.newyeardaydream.countdown.SystemTimeSource
import io.github.aolifer.newyeardaydream.countdown.TimeSource
import io.github.aolifer.newyeardaydream.scene.SceneView

/** Что показывать в полноэкранной сцене. */
enum class SceneMode(val id: String) {

    /** Настоящий отсчёт до Нового года. */
    LIVE("live"),

    /** Демо: до праздника десять секунд — так видно, как отсчёт переходит в салют. */
    DEMO_COUNTDOWN("demo_countdown"),

    /** Демо: праздник уже наступил. */
    DEMO_CELEBRATION("demo_celebration");

    fun createTimeSource(): TimeSource = when (this) {
        LIVE -> SystemTimeSource
        DEMO_COUNTDOWN -> DemoTimeSource.secondsBeforeNewYear(DEMO_LEAD_SECONDS)
        DEMO_CELEBRATION -> DemoTimeSource.celebrating()
    }

    companion object {
        const val DEMO_LEAD_SECONDS = 10L

        fun fromId(id: String?): SceneMode = entries.firstOrNull { it.id == id } ?: LIVE
    }
}

/**
 * Полноэкранный режим «всегда на экране»: та же сцена, что и в заставке, но открытая вручную —
 * например, на праздник, когда хочется, чтобы отсчёт висел всё время.
 *
 * В отличие от заставки, сцена здесь реагирует на пульт: ОК запускает салют, «Назад» закрывает.
 */
class SceneActivity : Activity() {

    private lateinit var sceneView: SceneView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Пока сцена открыта, телевизор не гасит экран.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        sceneView = SceneView(this).apply {
            showHint = true
        }
        applyMode(intent)

        setContentView(sceneView)

        // Только после setContentView: пока у окна нет decor-вида, обращение к insetsController падает.
        hideSystemBars()
    }

    /**
     * Если сцену запускают снова, пока она уже открыта, Android не создаёт новый экран,
     * а присылает новый намерение сюда — показываем уже другой режим.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyMode(intent)
    }

    private fun applyMode(launchIntent: Intent?) {
        val mode = SceneMode.fromId(launchIntent?.getStringExtra(EXTRA_MODE))
        sceneView.timeSource = mode.createTimeSource()
    }

    override fun onStart() {
        super.onStart()
        sceneView.start()
    }

    override fun onStop() {
        sceneView.stop()
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Старые Android сбрасывают флаги полноэкранного режима при смене фокуса — возвращаем их.
        if (hasFocus) hideSystemBars()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_CENTER,
        KeyEvent.KEYCODE_ENTER,
        KeyEvent.KEYCODE_NUMPAD_ENTER,
        KeyEvent.KEYCODE_SPACE,
        -> {
            sceneView.launchFirework()
            true
        }

        else -> super.onKeyDown(keyCode, event)
    }

    /** Прячет статусную панель и панель навигации, чтобы сцена заняла весь экран. */
    @Suppress("DEPRECATION")
    private fun hideSystemBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.apply {
                hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                )
        }
    }

    companion object {
        const val EXTRA_MODE = "io.github.aolifer.newyeardaydream.extra.MODE"

        fun createIntent(context: Context, mode: SceneMode): Intent =
            Intent(context, SceneActivity::class.java).putExtra(EXTRA_MODE, mode.id)
    }
}
