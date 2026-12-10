package com.hentaiverse.app.core.service

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import timber.log.Timber

/**
 * 后台保活与电池优化白名单控制器。
 */
object KeepAliveController {

    fun start(context: Context) {
        val intent = Intent(context, HvKeepAliveService::class.java).apply {
            action = HvKeepAliveService.ACTION_START
        }
        try {
            ContextCompat.startForegroundService(context, intent)
        } catch (t: Throwable) {
            Timber.w(t, "Unable to start HvKeepAliveService (background start restriction?)")
        }
    }

    fun stop(context: Context) {
        try {
            context.stopService(Intent(context, HvKeepAliveService::class.java))
        } catch (t: Throwable) {
            Timber.w(t, "Unable to stop HvKeepAliveService")
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(PowerManager::class.java) ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    @SuppressLint("BatteryLife")
    fun createBatteryOptimizationIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun createBatterySettingsFallbackIntent(): Intent {
        return Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
