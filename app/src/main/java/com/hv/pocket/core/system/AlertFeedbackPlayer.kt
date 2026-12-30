package com.hv.pocket.core.system

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.hv.pocket.feature.battle.domain.RuleAlertSound
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 战斗规则「系统动作」的执行器：提示音 + 振动。
 *
 * 提示音用系统 [ToneGenerator]，不打包任何音频资源；
 * 振动走 [VibratorManager]（API 31+），强度不支持时系统会退化为默认振动。
 */
@Singleton
class AlertFeedbackPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val toneLock = Any()
    private var toneGenerator: ToneGenerator? = null
    private var lastToneVolume: Int = -1

    private val vibrator: Vibrator? by lazy {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                manager.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
        }.getOrNull()
    }

    /** 播放一次短提示音，[volumePercent] 为 0..100 的相对音量。 */
    fun play(sound: RuleAlertSound, volumePercent: Int) {
        val vol = volumePercent.coerceIn(0, 100)
        val toneType = when (sound) {
            RuleAlertSound.NOTIFICATION -> ToneGenerator.TONE_PROP_ACK
            RuleAlertSound.ALARM -> ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD
            RuleAlertSound.CLICK -> ToneGenerator.TONE_PROP_BEEP
            RuleAlertSound.BEEP -> ToneGenerator.TONE_PROP_BEEP2
        }
        synchronized(toneLock) {
            val tone = runCatching {
                if (toneGenerator == null || lastToneVolume != vol) {
                    runCatching { toneGenerator?.release() }
                    toneGenerator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, vol)
                    lastToneVolume = vol
                }
                toneGenerator
            }.getOrNull() ?: return
            runCatching { tone.startTone(toneType, 250) }
        }
    }

    /** 触发一次振动。 */
    fun vibrate(durationMs: Int, amplitude: Int) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val duration = durationMs.coerceIn(20, 5000).toLong()
        val amp = amplitude.coerceIn(1, 255)
        runCatching {
            if (v.hasAmplitudeControl()) {
                v.vibrate(VibrationEffect.createOneShot(duration, amp))
            } else {
                v.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    private val wakeLockLock = Any()
    private var battleLoopWakeLock: PowerManager.WakeLock? = null

    /** 生命火花触发等需要强提醒的场合：一段明显的长振动。 */
    fun vibrateLong() = vibrate(durationMs = 800, amplitude = 255)

    /** 小马答题（Riddlemaster）警告：三连强振动 + 跟随系统媒体音量的提示音。 */
    fun alertRiddle() {
        synchronized(toneLock) {
            runCatching {
                val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 80)
                tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 650)
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
                    { runCatching { tone.release() } },
                    800L,
                )
            }
        }
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val timings = longArrayOf(0L, 360L, 160L, 360L, 160L, 520L)
        val amplitudes = intArrayOf(0, 255, 0, 255, 0, 255)
        runCatching {
            if (v.hasAmplitudeControl()) {
                v.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                v.vibrate(VibrationEffect.createWaveform(timings, -1))
            }
        }
    }

    /** 息屏半自动期间持有 CPU 部分唤醒锁（带 10 分钟安全超时，防止异常泄露耗电）。 */
    fun acquireBattleLoopWakeLock(timeoutMs: Long = 10 * 60 * 1000L) {
        synchronized(wakeLockLock) {
            runCatching {
                val wl = battleLoopWakeLock ?: run {
                    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
                    pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "HVPocket:BattleLoop").apply {
                        setReferenceCounted(false)
                    }.also { battleLoopWakeLock = it }
                }
                wl.acquire(timeoutMs)
            }
        }
    }

    /** 释放息屏半自动唤醒锁。 */
    fun releaseBattleLoopWakeLock() {
        synchronized(wakeLockLock) {
            runCatching {
                val wl = battleLoopWakeLock
                if (wl != null && wl.isHeld) {
                    wl.release()
                }
            }
        }
    }
}
