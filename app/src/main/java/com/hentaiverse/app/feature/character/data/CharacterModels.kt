package com.hentaiverse.app.feature.character.data

data class PersonaOption(
    val id: String,
    val name: String,
    val isSelected: Boolean,
)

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

data class StatEntry(
    val label: String,
    val value: String,
)

data class StatGroup(
    val title: String,
    val entries: List<StatEntry>,
)

enum class GpUnit {
    GP,
    KGP,
}

data class CurrencyBalances(
    val credits: String = "—",
    val hath: String = "—",
    val gp: String = "—",
    val gpUnit: GpUnit = GpUnit.GP,
    val updatedAtMillis: Long = 0L,
)

data class CharacterOverviewPage(
    val isLoggedIn: Boolean,
    val isInBattle: Boolean = false,
    val stamina: String = "—",
    val levelText: String = "—",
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
)
