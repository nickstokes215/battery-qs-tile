package ru.nickstokes215.batteryqs

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat

// Заголовок плитки берётся из строк и на лету не собирается из процента:
// на OxygenOS смена заголовка выкидывает плитку из шторки.
// Процент и знак зарядки живут только в подписи. Между числом и знаком один пробел.
// На зарядке вместо % стоит ϟ.
// У каждой ступени своё имя значка. Один ресурс на все уровни оболочка запоминает.
class BatteryTileService : TileService() {

    private var batteryReceiver: BroadcastReceiver? = null
    private var isListening = false

    override fun onStartListening() {
        super.onStartListening()
        isListening = true
        updateTile()
        registerBatteryReceiver()
    }

    override fun onStopListening() {
        super.onStopListening()
        isListening = false
        unregisterBatteryReceiver()
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) {
            unlockAndRun { openBatteryPro() }
        } else {
            openBatteryPro()
        }
    }

    private fun openBatteryPro() {
        val launch = packageManager.getLaunchIntentForPackage(BATTERY_PRO_PACKAGE)
        val intent = if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            launch
        } else {
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=$BATTERY_PRO_PACKAGE&hl=ru")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pending = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        val snapshot = readBattery()
        val charging = snapshot.plugged

        tile.label = getString(R.string.tile_label)
        tile.subtitle = if (charging) "${snapshot.level} ϟ" else "${snapshot.level} %"
        tile.state = if (charging) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.icon = android.graphics.drawable.Icon.createWithResource(
            this,
            iconFor(snapshot.level, charging)
        )
        tile.contentDescription = if (charging) {
            "${getString(R.string.tile_label)} ${snapshot.level} ϟ"
        } else {
            "${getString(R.string.tile_label)} ${snapshot.level} %"
        }
        tile.updateTile()
    }

    private fun iconFor(level: Int, plugged: Boolean): Int {
        val n = level.coerceIn(0, 100)
        return if (plugged) {
            when {
                n <= 5 -> R.drawable.bat_c_0_5
                n <= 15 -> R.drawable.bat_c_6_15
                n <= 30 -> R.drawable.bat_c_16_30
                n <= 45 -> R.drawable.bat_c_31_45
                n <= 60 -> R.drawable.bat_c_46_60
                n <= 75 -> R.drawable.bat_c_61_75
                n <= 90 -> R.drawable.bat_c_76_90
                n <= 99 -> R.drawable.bat_c_91_99
                else -> R.drawable.bat_c_100
            }
        } else {
            when {
                n <= 5 -> R.drawable.bat_0_5
                n <= 15 -> R.drawable.bat_6_15
                n <= 30 -> R.drawable.bat_16_30
                n <= 45 -> R.drawable.bat_31_45
                n <= 60 -> R.drawable.bat_46_60
                n <= 75 -> R.drawable.bat_61_75
                n <= 90 -> R.drawable.bat_76_90
                n <= 99 -> R.drawable.bat_91_99
                else -> R.drawable.bat_100
            }
        }
    }

    private fun readBattery(): BatterySnapshot {
        val sticky = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = sticky?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = sticky?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val plugged = (sticky?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        val percent = if (level >= 0 && scale > 0) (level * 100) / scale else {
            val manager = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        }
        return BatterySnapshot(percent.coerceIn(0, 100), plugged)
    }

    private fun registerBatteryReceiver() {
        if (batteryReceiver != null) return
        batteryReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (isListening) updateTile()
            }
        }
        ContextCompat.registerReceiver(
            this,
            batteryReceiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    private fun unregisterBatteryReceiver() {
        batteryReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: Exception) {
            }
            batteryReceiver = null
        }
    }

    private data class BatterySnapshot(val level: Int, val plugged: Boolean)

    private companion object {
        const val BATTERY_PRO_PACKAGE = "ch.smalltech.battery.pro"
    }
}
