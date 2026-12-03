package io.github.aolifer.newyeardaydream.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import io.github.aolifer.newyeardaydream.R
import io.github.aolifer.newyeardaydream.countdown.CountdownCalculator
import io.github.aolifer.newyeardaydream.countdown.CountdownPhase
import io.github.aolifer.newyeardaydream.dream.DreamSettings
import io.github.aolifer.newyeardaydream.dream.NewYearDreamService
import io.github.aolifer.newyeardaydream.settings.AppSettings
import io.github.aolifer.newyeardaydream.settings.SnowIntensity

/**
 * Главный экран: показывает, сколько осталось до праздника, и помогает включить заставку.
 * Заставку в Android выбирает пользователь в настройках устройства — приложение может только
 * подсказать, выбрана ли она, и открыть нужный экран.
 */
class MainActivity : Activity() {

    private lateinit var settings: AppSettings
    private lateinit var countdownView: TextView
    private lateinit var dreamStatusView: TextView
    private lateinit var snowButton: Button

    private val handler = Handler(Looper.getMainLooper())

    /** Обновляет отсчёт точно на границе секунды, чтобы цифры не менялись с опозданием. */
    private val tick = object : Runnable {
        override fun run() {
            showCountdown()
            handler.postDelayed(this, MILLIS_PER_SECOND - System.currentTimeMillis() % MILLIS_PER_SECOND + TICK_GUARD_MILLIS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        settings = AppSettings(this)
        countdownView = findViewById(R.id.countdown)
        dreamStatusView = findViewById(R.id.dream_status)
        snowButton = findViewById(R.id.btn_snow)

        findViewById<Button>(R.id.btn_show).setOnClickListener {
            startActivity(SceneActivity.createIntent(this, SceneMode.LIVE))
        }
        findViewById<Button>(R.id.btn_fireworks).setOnClickListener {
            startActivity(SceneActivity.createIntent(this, SceneMode.DEMO_CELEBRATION))
        }
        findViewById<Button>(R.id.btn_system_settings).setOnClickListener { openDreamSettings() }
        snowButton.setOnClickListener {
            // На пульте удобнее одна кнопка, которая перелистывает варианты, чем список.
            settings.snowIntensity = settings.snowIntensity.next()
            showSnowIntensity()
        }

        // Иначе фокус при открытии захватывает ScrollView, и первая кнопка не подсвечивается.
        findViewById<Button>(R.id.btn_show).requestFocus()

        // Необязательный параметр запуска: открыть сразу сцену в заданном режиме.
        // Так сцену удобно показывать командой adb или с другого приложения, не заходя в меню.
        intent?.getStringExtra(SceneActivity.EXTRA_MODE)?.let { modeId ->
            startActivity(SceneActivity.createIntent(this, SceneMode.fromId(modeId)))
        }
    }

    override fun onStart() {
        super.onStart()
        // Обновляем всё заново: пользователь мог сменить заставку, пока экран был свёрнут.
        showCountdown()
        showSnowIntensity()
        showDreamStatus()
        handler.post(tick)
    }

    override fun onStop() {
        handler.removeCallbacks(tick)
        super.onStop()
    }

    private fun showCountdown() {
        val state = CountdownCalculator.compute(System.currentTimeMillis())
        if (state.phase == CountdownPhase.CELEBRATING) {
            countdownView.setText(R.string.title_celebrating)
            return
        }

        val parts = ArrayList<String>(COUNTDOWN_PARTS)
        fun part(value: Int, pluralRes: Int) {
            parts.add("$value ${resources.getQuantityString(pluralRes, value, value)}")
        }
        // В последние сутки дни не показываем: «0 дней» только сбивает с толку.
        if (state.days > 0) part(state.days, R.plurals.unit_days)
        part(state.hours, R.plurals.unit_hours)
        part(state.minutes, R.plurals.unit_minutes)
        part(state.seconds, R.plurals.unit_seconds)
        countdownView.text = parts.joinToString(PARTS_SEPARATOR)
    }

    private fun showSnowIntensity() {
        val label = when (settings.snowIntensity) {
            SnowIntensity.AUTO -> R.string.snow_auto
            SnowIntensity.LIGHT -> R.string.snow_light
            SnowIntensity.HEAVY -> R.string.snow_heavy
        }
        snowButton.text = getString(R.string.btn_snow, getString(label))
    }

    private fun showDreamStatus() {
        val selected = isDreamSelected()
        dreamStatusView.setText(if (selected) R.string.dream_status_active else R.string.dream_status_inactive)
        dreamStatusView.setTextColor(color(if (selected) R.color.mint else R.color.accent))
    }

    /** True, если заставка включена в системе и среди выбранных есть наша. */
    private fun isDreamSelected(): Boolean {
        if (Settings.Secure.getInt(contentResolver, DreamSettings.KEY_ENABLED, 1) == 0) return false
        val selected = Settings.Secure.getString(contentResolver, DreamSettings.KEY_COMPONENTS)
        val ours = ComponentName(this, NewYearDreamService::class.java)
        return DreamSettings.isDreamSelected(selected, ours)
    }

    /**
     * Открывает настройки, где выбирается заставка.
     *
     * На одних телевизорах есть отдельный экран заставок, на других (например, Xiaomi с Google TV)
     * он спрятан внутри общих настроек, и стандартный адрес не отвечает. Пробуем адреса по очереди.
     */
    private fun openDreamSettings() {
        for (action in DREAM_SETTINGS_ACTIONS) {
            try {
                startActivity(Intent(action))
                return
            } catch (e: ActivityNotFoundException) {
                // Этого экрана на устройстве нет — пробуем следующий.
            }
        }
        Toast.makeText(this, R.string.error_no_settings, Toast.LENGTH_SHORT).show()
    }

    private fun color(colorRes: Int): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            getColor(colorRes)
        } else {
            @Suppress("DEPRECATION")
            resources.getColor(colorRes)
        }

    private companion object {
        const val MILLIS_PER_SECOND = 1000L
        const val TICK_GUARD_MILLIS = 25L
        const val COUNTDOWN_PARTS = 4
        const val PARTS_SEPARATOR = " · "

        /** Адреса экранов настроек — от самого точного к самому общему. */
        val DREAM_SETTINGS_ACTIONS = listOf(Settings.ACTION_DREAM_SETTINGS, Settings.ACTION_SETTINGS)
    }
}
