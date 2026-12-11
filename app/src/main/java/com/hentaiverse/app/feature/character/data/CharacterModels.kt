package com.hentaiverse.app.feature.character.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
@Immutable
data class PersonaOption(
    val id: String,
    val name: String,
    val isSelected: Boolean,
)

@Serializable
@Immutable
data class PrimaryAttributeItem(
    val key: String,            // "str", "dex", "agi", "end", "int", "wis"
    val name: String,           // "Strength", etc.
    val base: Int,
    val redBonus: Int,
    val blueBonus: Int,
    val nextPointExpCost: String,
    val canIncrement: Boolean = true,
    val canDecrement: Boolean = true,
    val pendingDelta: Int = 0,
)

@Serializable
@Immutable
data class StatEntry(
    val label: String,
    val value: String,
)

@Serializable
@Immutable
data class StatGroup(
    val title: String,
    val entries: List<StatEntry>,
)

@Serializable
enum class GpUnit {
    GP,
    KGP,
}

@Serializable
@Immutable
data class CurrencyBalances(
    val credits: String = "-",
    val hath: String = "-",
    val gp: String = "-",
    val gpUnit: GpUnit = GpUnit.GP,
    val updatedAtMillis: Long = 0L,
)

@Immutable
data class LevelProgressInfo(
    val level: Int,
    val isMaxLevel: Boolean,
    val totalExp: Long,
    val nextLevelTotalExp: Long,
    val expToNext: Long,
    val currentLevelExp: Long,
    val currentLevelRequired: Long,
    val progressPercent: Double,
)

@Serializable
@Immutable
data class CharacterOverviewPage(
    val isLoggedIn: Boolean,
    val isInBattle: Boolean = false,
    val stamina: String = "-",
    val staminaStatusText: String = "",
    val staminaDrainWarning: String = "",
    val navbarWarnings: List<String> = emptyList(),
    val levelText: String = "Lv.-",
    val difficultyName: String = "",
    val levelNumber: Int? = null,
    val levelOnlyText: String = "Lv.-",
    val totalExp: Long? = null,
    val nextLevelTotalExp: Long? = null,
    val expToNextLevel: Long? = null,
    val worldName: String = "Persistent",
    val worldSeasonText: String = "",
    val personas: List<PersonaOption> = emptyList(),
    val personaSlotsText: String = "",
    val canCreatePersonaClone: Boolean = false,
    val canCreatePersonaBlank: Boolean = false,
    val personaFormAction: String = "https://hentaiverse.org/?s=Character&ss=ch",
    val personaHiddenInputs: Map<String, String> = emptyMap(),
    val attributes: List<PrimaryAttributeItem> = emptyList(),
    val usableExpText: String = "",
    val usableExp: Long? = null,
    val totalAllocCostText: String = "",
    val isekaiBonusText: String = "",
    val attrFormAction: String = "https://hentaiverse.org/?s=Character&ss=ch",
    val attrHiddenInputs: Map<String, String> = emptyMap(),
    /** Maps attribute key ("str", "dex", ...) to form input field name */
    val attrInputNames: Map<String, String> = emptyMap(),
    /** True when the HV form expects total base value instead of delta per attribute. */
    val attrSubmitTotalValue: Boolean = false,
    val equipmentProficiencies: List<StatEntry> = emptyList(),
    val magicProficiencies: List<StatEntry> = emptyList(),
    val combatStatGroups: List<StatGroup> = emptyList(),
    /** True when HV navbar/page shows unread MoogleMail (`ygm.png` / "You Got Mail"). */
    val hasUnreadMail: Boolean = false,
) {
    /** True when stamina has low-riddle-accuracy drain penalty or is Exhausted. */
    val hasStaminaAbnormal: Boolean
        get() = staminaDrainWarning.isNotBlank() ||
            staminaStatusText.contains("Exhausted", ignoreCase = true) ||
            staminaStatusText.contains("筋疲力尽")

    /**
     * 计算当前等级升级进度（沿用 HV 官方及 HV Utils 经验公式）。
     */
    fun computeLevelProgress(): LevelProgressInfo? {
        val lv = levelNumber ?: return null
        if (lv >= 500) {
            return LevelProgressInfo(
                level = lv,
                isMaxLevel = true,
                totalExp = totalExp ?: 0L,
                nextLevelTotalExp = nextLevelTotalExp ?: (totalExp ?: 0L),
                expToNext = 0L,
                currentLevelExp = 0L,
                currentLevelRequired = 0L,
                progressPercent = 100.0,
            )
        }
        val cur = totalExp ?: return null
        val up = nextLevelTotalExp ?: return null
        val next = expToNextLevel ?: (up - cur).coerceAtLeast(0L)
        val levelStart = Math.round(
            Math.pow(lv + 3.0, Math.pow(2.850263212287058, 1.0 + lv / 1000.0)),
        )
        val curInLevel = (cur - levelStart).coerceAtLeast(0L)
        val spanInLevel = (up - levelStart).coerceAtLeast(1L)
        val pct = ((curInLevel.toDouble() / spanInLevel.toDouble()) * 100.0).coerceIn(0.0, 100.0)
        return LevelProgressInfo(
            level = lv,
            isMaxLevel = false,
            totalExp = cur,
            nextLevelTotalExp = up,
            expToNext = next,
            currentLevelExp = curInLevel,
            currentLevelRequired = spanInLevel,
            progressPercent = pct,
        )
    }

    companion object {
        /** 冷启动默认骨架数据：完整保留主页布局，所有待更新数值用 "-" 占位，拉取到实数据时原地刷新。 */
        val PLACEHOLDER: CharacterOverviewPage = CharacterOverviewPage(
            isLoggedIn = true,
            stamina = "-",
            levelText = "Lv.-",
            worldName = "Persistent",
            personas = listOf(PersonaOption(id = "", name = "-", isSelected = true)),
            personaSlotsText = "-",
            attributes = listOf(
                PrimaryAttributeItem("str", "Strength", 0, 0, 0, "-", canIncrement = false, canDecrement = false),
                PrimaryAttributeItem("dex", "Dexterity", 0, 0, 0, "-", canIncrement = false, canDecrement = false),
                PrimaryAttributeItem("agi", "Agility", 0, 0, 0, "-", canIncrement = false, canDecrement = false),
                PrimaryAttributeItem("end", "Endurance", 0, 0, 0, "-", canIncrement = false, canDecrement = false),
                PrimaryAttributeItem("int", "Intelligence", 0, 0, 0, "-", canIncrement = false, canDecrement = false),
                PrimaryAttributeItem("wis", "Wisdom", 0, 0, 0, "-", canIncrement = false, canDecrement = false),
            ),
            usableExpText = "-",
            equipmentProficiencies = listOf(
                StatEntry("One-Handed", "-"),
                StatEntry("Two-Handed", "-"),
                StatEntry("Dual-Wielding", "-"),
                StatEntry("Staff", "-"),
                StatEntry("Cloth Armor", "-"),
                StatEntry("Light Armor", "-"),
                StatEntry("Heavy Armor", "-"),
            ),
            magicProficiencies = listOf(
                StatEntry("Elemental", "-"),
                StatEntry("Divine", "-"),
                StatEntry("Forbidden", "-"),
                StatEntry("Deprecating", "-"),
                StatEntry("Supportive", "-"),
            ),
            combatStatGroups = listOf(
                StatGroup(
                    "Vitals",
                    listOf(
                        StatEntry("Base Health", "-"),
                        StatEntry("Base Mana", "-"),
                        StatEntry("Base Spirit", "-"),
                        StatEntry("Mana Regen", "-"),
                        StatEntry("Spirit Regen", "-"),
                    ),
                ),
                StatGroup(
                    "Mainhand Attack",
                    listOf(
                        StatEntry("Crushing Damage", "-"),
                        StatEntry("Accuracy", "-"),
                        StatEntry("Crit Multiplier", "-"),
                        StatEntry("Attack Speed Bonus", "-"),
                    ),
                ),
                StatGroup(
                    "Magic Attack",
                    listOf(
                        StatEntry("Damage Bonus", "-"),
                        StatEntry("Mana Cost Modifier", "-"),
                        StatEntry("Cast Speed Bonus", "-"),
                    ),
                ),
                StatGroup(
                    "Avoidance",
                    listOf(
                        StatEntry("Evade", "-"),
                        StatEntry("Block", "-"),
                        StatEntry("Parry", "-"),
                        StatEntry("Resist", "-"),
                    ),
                ),
                StatGroup(
                    "Compromise",
                    listOf(
                        StatEntry("Interference", "-"),
                        StatEntry("Burden", "-"),
                    ),
                ),
                StatGroup(
                    "Damage Mitigation",
                    listOf(
                        StatEntry("Physical", "-"),
                        StatEntry("Magical", "-"),
                        StatEntry("Fire", "-"),
                        StatEntry("Cold", "-"),
                        StatEntry("Elec", "-"),
                        StatEntry("Wind", "-"),
                        StatEntry("Holy", "-"),
                        StatEntry("Dark", "-"),
                    ),
                ),
            ),
        )
    }
}
