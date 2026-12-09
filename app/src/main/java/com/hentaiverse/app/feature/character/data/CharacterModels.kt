package com.hentaiverse.app.feature.character.data

import androidx.compose.runtime.Immutable

@Immutable
data class PersonaOption(
    val id: String,
    val name: String,
    val isSelected: Boolean,
)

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

@Immutable
data class StatEntry(
    val label: String,
    val value: String,
)

@Immutable
data class StatGroup(
    val title: String,
    val entries: List<StatEntry>,
)

enum class GpUnit {
    GP,
    KGP,
}

@Immutable
data class CurrencyBalances(
    val credits: String = "-",
    val hath: String = "-",
    val gp: String = "-",
    val gpUnit: GpUnit = GpUnit.GP,
    val updatedAtMillis: Long = 0L,
)

@Immutable
data class CharacterOverviewPage(
    val isLoggedIn: Boolean,
    val isInBattle: Boolean = false,
    val stamina: String = "-",
    val levelText: String = "Lv.-",
    val worldName: String = "Persistent",
    val personas: List<PersonaOption> = emptyList(),
    val personaSlotsText: String = "",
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
) {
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
