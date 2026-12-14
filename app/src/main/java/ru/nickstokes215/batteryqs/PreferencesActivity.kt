package ru.nickstokes215.batteryqs

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings

// Долгое нажатие плитки. Своего экрана нет: активность сразу открывает статистику и закрывается.
// Не добавлять сюда разметку. Запасной ход — настройки батареи, если статистики на системе нет.
class PreferencesActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            val intent = Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            startActivity(intent)
        } catch (e: Exception) {
            try {
                val fallback = Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
                fallback.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                startActivity(fallback)
            } catch (_: Exception) {}
        }

        finish()
    }
}
