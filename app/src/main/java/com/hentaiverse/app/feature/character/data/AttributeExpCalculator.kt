package com.hentaiverse.app.feature.character.data

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * HentaiVerse 主属性（Strength / Dexterity / Agility / Endurance / Intelligence / Wisdom）经验消耗计算器。
 *
 * 公式来源 https://ehwiki.org/wiki/Character_Stats#Experience_Point_Allocation ：
 *   totalExp(s) = (s + 1)^(2.5475566751265^(1 + s / 950))
 *   stepCost(s) = totalExp(s + 1) - totalExp(s)
 */
object AttributeExpCalculator {

    private const val EXP_BASE = 2.5475566751265
    private const val EXP_DIVISOR = 950.0

    fun totalExpForStat(stat: Int): Long {
        if (stat <= 0) return 0L
        val exponent = EXP_BASE.pow(1.0 + stat / EXP_DIVISOR)
        val raw = (stat + 1).toDouble().pow(exponent)
        return raw.roundToLong()
    }

    /** 将某属性从 [currentStat] 提升 1 点到 `currentStat + 1` 所需的经验值。 */
    fun stepCost(currentStat: Int): Long {
        val safe = currentStat.coerceAtLeast(0)
        return (totalExpForStat(safe + 1) - totalExpForStat(safe)).coerceAtLeast(0L)
    }

    /**
     * 计算将属性从 [baseStat] 调整到 `baseStat + delta` 的总经验变化量：
     *  - `delta > 0` 返回正数（消耗经验）
     *  - `delta < 0` 返回负数（返还经验）
     */
    fun deltaCost(baseStat: Int, delta: Int): Long {
        if (delta == 0) return 0L
        val target = (baseStat + delta).coerceAtLeast(0)
        return totalExpForStat(target) - totalExpForStat(baseStat.coerceAtLeast(0))
    }

    fun formatExp(value: Long): String =
        NumberFormat.getIntegerInstance(Locale.US).format(value)
}
